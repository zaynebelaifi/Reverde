import unittest
import numpy as np
from raster_metrics import summarize, tile_urls


class RasterMetricsTest(unittest.TestCase):
    def test_worldcover_percentages_use_only_the_polygon_samples(self):
        values = np.array([[10, 10], [40, 40]], dtype='uint8')
        result = summarize(values, np.ones((2, 2), dtype=bool), np.array([36., 36.]), 100., 'land-cover-sync')
        self.assertEqual(result['forestCoverPct'], 50.)
        self.assertEqual(result['croplandPct'], 50.)

    def test_zero_hansen_loss_is_valid_data_not_missing_data(self):
        result = summarize(np.zeros((2, 2), dtype='uint8'), np.ones((2, 2), dtype=bool),
                           np.array([36., 36.]), 100., 'tree-cover-loss-sync')
        self.assertEqual(result['treeCoverLossHa'], 0.)

    def test_incomplete_raster_cannot_write_a_fabricated_zero(self):
        with self.assertRaises(ValueError):
            summarize(np.full((2, 2), 255, dtype='uint8'), np.ones((2, 2), dtype=bool),
                      np.array([36., 36.]), 100., 'tree-cover-loss-sync')

    def test_tile_edges_include_both_source_tiles(self):
        worldcover = list(tile_urls((8.9, 36.1, 9.1, 36.2), 'land-cover-sync'))
        self.assertEqual(len(worldcover), 2)
        self.assertTrue(any('N36E006' in url for url in worldcover))
        self.assertTrue(any('N36E009' in url for url in worldcover))
        hansen = list(tile_urls((9.9, 36.1, 10.1, 36.2), 'tree-cover-loss-sync'))
        self.assertTrue(any('40N_000E' in url for url in hansen))
        self.assertTrue(any('40N_010E' in url for url in hansen))


if __name__ == '__main__':
    unittest.main()
