#!/bin/sh
set -eu
cd /graph
printf '%s  /input/el-salvador.osm.pbf\n' "$OSM_SHA256" | sha256sum -c -
# Complete OSM ways in a small San Salvador rectangle. Never fabricate roads at its edge.
if [ ! -f graph.sha256 ] || [ "$(cat graph.sha256)" != "$OSM_SHA256" ]; then
  if [ -f graph.sha256 ]; then
    echo 'Existing graph differs; use a new empty graph directory to retain reproducibility.' >&2
    exit 1
  fi
  osmium extract --bbox=-89.35,13.58,-89.05,13.85 --strategy=complete_ways /input/el-salvador.osm.pbf -o san-salvador.osm.pbf --overwrite
  valhalla_build_config --mjolnir-tile-dir /graph/tiles --mjolnir-tile-extract /graph/tiles.tar > valhalla.json
  valhalla_build_tiles -c valhalla.json san-salvador.osm.pbf
  valhalla_build_extract -c valhalla.json
  printf '%s' "$OSM_SHA256" > graph.sha256
fi
exec valhalla_service valhalla.json 2
