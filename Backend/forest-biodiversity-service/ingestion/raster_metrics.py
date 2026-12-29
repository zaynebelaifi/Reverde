"""Sample public WorldCover/Hansen rasters for supplied H3 polygons.

Input/output are JSON on stdin/stdout. No credentials or database access are needed.
Results are mapped raster estimates, not validated forest inventories or causal fire loss.
"""
import json
import math
import sys
from contextlib import ExitStack

import numpy as np
import rasterio
from rasterio.enums import Resampling
from rasterio.features import geometry_mask
from rasterio.transform import from_bounds
from rasterio.vrt import WarpedVRT


def tile_urls(bounds, job):
    west, south, east, north = bounds
    step = 3 if job == 'land-cover-sync' else 10
    for lat in range(math.floor(south / step) * step, math.floor(north / step) * step + 1, step):
        for lon in range(math.floor(west / step) * step, math.floor(east / step) * step + 1, step):
            latitude = lat if step == 3 else lat + step
            tile = f"{'N' if latitude >= 0 else 'S'}{abs(latitude):02d}{'E' if lon >= 0 else 'W'}{abs(lon):03d}"
            if step == 3:
                yield f'https://esa-worldcover.s3.eu-central-1.amazonaws.com/v200/2021/map/ESA_WorldCover_10m_2021_v200_{tile}_Map.tif'
            else:
                # Hansen names its tiles by the north-west corner, unlike WorldCover.
                tile = f"{abs(latitude):02d}{'N' if latitude >= 0 else 'S'}_{abs(lon):03d}{'E' if lon >= 0 else 'W'}"
                yield f'https://storage.googleapis.com/earthenginepartners-hansen/GFC-2025-v1.13/Hansen_GFC-2025-v1.13_lossyear_{tile}.tif'


def summarize(values, inside, latitudes, area_ha, job):
    valid = inside & (values != 255)
    if job == 'land-cover-sync':
        valid &= values != 0
    if not inside.any() or np.count_nonzero(valid) < np.count_nonzero(inside) * .95:
        raise ValueError('Raster covers less than 95% of this cell; no metric was written')
    weights = np.broadcast_to(np.cos(np.deg2rad(latitudes))[:, None], values.shape)
    denominator = weights[valid].sum()
    fraction = lambda mask: float(weights[valid & mask].sum() / denominator)
    if job == 'tree-cover-loss-sync':
        return {'treeCoverLossHa': round(fraction((values > 0) & (values <= 25)) * area_ha, 3)}
    classes = {'treeCoverPct': [10, 95], 'shrublandPct': [20], 'grasslandPct': [30], 'croplandPct': [40], 'builtUpPct': [50]}
    result = {name: round(fraction(np.isin(values, codes)) * 100, 3) for name, codes in classes.items()}
    result['forestCoverPct'] = result['treeCoverPct']
    return result


def run(payload):
    job = payload['job']
    if job not in ('land-cover-sync', 'tree-cover-loss-sync'):
        raise ValueError('Unsupported raster job')
    size = int(payload.get('sampleSize', 128))
    if not 32 <= size <= 256:
        raise ValueError('sampleSize must be between 32 and 256')
    rows = []
    with ExitStack() as stack:
        stack.enter_context(rasterio.Env(GDAL_DISABLE_READDIR_ON_OPEN='EMPTY_DIR',
            CPL_VSIL_CURL_ALLOWED_EXTENSIONS='.tif', GDAL_HTTP_TIMEOUT='45',
            GDAL_HTTP_MAX_RETRY='2', GDAL_HTTP_RETRY_DELAY='2', GDAL_CACHEMAX=64))
        datasets = {}
        for cell in payload['cells']:
            geometry = cell['geometry']
            coordinates = np.asarray(geometry['coordinates'][0])
            west, south = coordinates.min(axis=0)
            east, north = coordinates.max(axis=0)
            bounds = (float(west), float(south), float(east), float(north))
            transform = from_bounds(*bounds, size, size)
            inside = geometry_mask([geometry], (size, size), transform, invert=True)
            values = np.full((size, size), 255, dtype='uint8')
            for url in tile_urls(bounds, job):
                if url not in datasets:
                    datasets[url] = stack.enter_context(rasterio.open(url))
                # A cell can straddle source tiles. Reproject each onto the SAME sample grid.
                with WarpedVRT(datasets[url], crs='EPSG:4326', transform=transform,
                        width=size, height=size, resampling=Resampling.nearest,
                        src_nodata=None, nodata=255) as vrt:
                    part = vrt.read(1)
                    valid = part != 255
                    values[valid] = part[valid]
            latitudes = north - (np.arange(size) + .5) * (north - south) / size
            metrics = summarize(values, inside, latitudes, float(cell['areaHa']), job)
            rows.append({'h3Index': cell['h3Index'], 'metrics': metrics,
                         'metadata': {'dataset': 'ESA WorldCover 2021 v200' if job == 'land-cover-sync' else 'Hansen GFC 2025 v1.13',
                             'period': '2021' if job == 'land-cover-sync' else '2001–2025',
                             'method': 'area-weighted systematic raster sample; approximate mapped estimate',
                             'sampleGrid': size, 'sampleCount': int(inside.sum()),
                             'license': 'CC BY 4.0'}})
            print(f"Sampled {len(rows)}/{len(payload['cells'])} cells", file=sys.stderr, flush=True)
    return {'rows': rows, 'read': len(rows)}


if __name__ == '__main__':
    try:
        json.dump(run(json.load(sys.stdin)), sys.stdout)
    except Exception as error:
        print(f'Raster import failed: {error}', file=sys.stderr)
        sys.exit(1)
