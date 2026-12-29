# ReVerde forest map design notes

## References studied

- TunisiaCiv: https://soneifos.github.io/tunisiaciv/#l=terrain&v=9.75,35.9372,6.22
- SIMD map: https://simd.scot/#/simd2020/BTTTFTT/9/-4.0000/55.9000/

The references were inspected for their visible structure and interaction model. The browser text surface confirms TunisiaCiv's hexagon/delegation controls and SIMD's map chooser, percentile choices, area finder, layer toggles, download actions, key/legend, and selected-area detail panel. Reference screenshots could not be emitted into the repository by the available browser bridge, so `docs/reference/` is intentionally not populated with fabricated images.

## Tokens to reproduce

- View: full-viewport map, with a compact translucent control bar over the map and a collapsible detail panel.
- Palette: dark charcoal controls (`#17202a`), warm off-white text (`#f5f1e8`), muted slate borders (`#62707d`), forest green (`#2f6b4f`), moss (`#78a85a`), amber (`#e7b34a`), orange (`#d9783c`), and fire red (`#b83b3b`). Use a five-class sequential ramp per selected metric, with a neutral gray for missing/insufficient data.
- Typography: system sans-serif for controls and body text; strong compact labels; tabular numerals for ranks and percentages.
- Hexagons: regular H3 cell polygons, thin low-opacity borders, metric-driven fills, stronger border and slight lift on hover, selected cell with a bright outline. Render only viewport cells and switch H3 resolution with zoom.
- Base layers: Terrain, Standard, and Satellite, each with visible attribution. Satellite is NASA GIBS VIIRS true color in this project.
- Main controls: Hexagons / Governorates / Delegations toggle, metric selector, five-quantile legend, percentile filter (All / top 20% / 10% / 5%), search/area finder, and download action.
- Detail panel: selected cell/area title, metric value and rank, data sufficiency status, species and threatened-species list, fire detections, a before/after chart, method/source disclosure, freshness, and limitations.
- Mobile: controls remain reachable at the top; detail panel changes into a bottom sheet with a drag/close affordance; map remains the primary surface.
- State: preserve layer, longitude/latitude/zoom, metric, geography mode, selection, and percentile in a URL hash. Leaflet view is latitude/longitude while the reference format is longitude/latitude, so conversion must be explicit.

## Interaction and accessibility requirements

- Debounce viewport changes and request only the current bounding box.
- Keyboard-focusable controls with visible focus rings, text equivalents for color-coded information, and an explicit insufficient-data label.
- Every layer has a Method view containing formula, thresholds, source/license, update time, and known limits.
- Fire markers are labelled satellite detections, not confirmed incidents. Footer text: `Indicative data, not an official alert. In case of danger, follow the instructions of the Protection civile.`

