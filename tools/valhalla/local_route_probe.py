# /// script
# requires-python = ">=3.12"
# dependencies = ["pyvalhalla==3.6.3"]
# ///
"""Build a local Valhalla graph and probe motorcycle routing without a server."""

import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

import valhalla


# Public landmarks near the western and eastern ends of Alameda Roosevelt.
POINTS = [(13.70077, -89.2243), (13.69818, -89.19228)]


def write_android_pack(output, config, destination):
    """Archive portable loose graph tiles and a config with no server or host paths."""
    portable = json.loads(json.dumps(config))
    mjolnir = portable["mjolnir"]
    for key in ("tile_dir", "tile_extract", "tile_url", "traffic_extract", "admin", "landmarks",
                "timezone", "transit_dir", "transit_feeds_dir"):
        mjolnir.pop(key, None)
    mjolnir["max_cache_size"] = 64 * 1024 * 1024
    portable["loki"]["actions"] = ["route"]
    portable.setdefault("logging", {})["type"] = ""
    portable.pop("httpd", None)
    for section in portable.values():
        if isinstance(section, dict):
            section.pop("service", None)
            if isinstance(section.get("logging"), dict):
                section["logging"]["type"] = ""
                section["logging"].pop("file_name", None)
    tiles = output / "tiles"
    destination.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(destination, "x", compression=ZIP_DEFLATED) as archive:
        archive.writestr(ZipInfo("valhalla.json"), json.dumps(portable), compress_type=ZIP_DEFLATED)
        for tile in sorted(tiles.rglob("*.gph")):
            entry = ZipInfo("tiles/" + tile.relative_to(tiles).as_posix())
            archive.writestr(entry, tile.read_bytes(), compress_type=ZIP_DEFLATED)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pbf", type=Path, help="Local OpenStreetMap extract")
    parser.add_argument("sha256", help="Expected SHA-256 of the extract")
    parser.add_argument("output", type=Path, help="New directory for graph and results")
    parser.add_argument("--android-pack", type=Path, help="Write an Android graph archive after the probes")
    args = parser.parse_args()

    with args.pbf.open("rb") as source:
        digest = hashlib.file_digest(source, "sha256").hexdigest()
    if digest != args.sha256.lower():
        parser.error(f"OSM extract SHA-256 does not match: {digest}")

    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=False)
    tiles = output / "tiles"
    tiles.mkdir()
    config = valhalla.get_config(tile_dir=tiles, tile_extract="")
    config_path = output / "valhalla.json"
    config_path.write_text(json.dumps(config, indent=2), encoding="utf-8")
    subprocess.run(
        [sys.executable, "-m", "valhalla", "valhalla_build_tiles", "-j", "2",
         "-c", str(config_path), str(args.pbf.resolve())],
        cwd=output,
        check=True,
    )

    actor = valhalla.Actor(config_path)
    result_summary = []
    for name, points in (("eastbound", POINTS), ("westbound", POINTS[::-1])):
        request = {
            "locations": [{"lat": lat, "lon": lon, "type": "break"} for lat, lon in points],
            "costing": "motorcycle",
            "units": "kilometers",
            "language": "es-ES",
            "shape_format": "polyline6",
            "directions_type": "instructions",
        }
        response = actor.route(request)
        trip = response["trip"]
        if trip["status"] != 0 or len(trip["legs"]) != 1:
            raise RuntimeError(f"{name}: expected a successful one-leg route")
        leg = trip["legs"][0]
        maneuvers = leg["maneuvers"]
        summary = trip["summary"]
        if (not leg["shape"] or len(maneuvers) < 2 or not all(
            item["travel_mode"] == "drive" and item["travel_type"] == "motorcycle"
            for item in maneuvers
        ) or summary["length"] <= 0 or summary["time"] <= 0):
            raise RuntimeError(f"{name}: missing usable motorcycle route evidence")

        # Replay calculated geometry, not measured GPS. This only validates graph attributes.
        trace = actor.trace_attributes({
            "encoded_polyline": leg["shape"],
            "shape_match": "edge_walk",
            "costing": "motorcycle",
            "filters": {
                "action": "include",
                "attributes": ["edge.names", "edge.id", "edge.road_class"],
            },
        })
        if not trace["edges"] or not any(edge.get("names") for edge in trace["edges"]):
            raise RuntimeError(f"{name}: missing named road edges in graph replay")

        (output / f"{name}.json").write_text(
            json.dumps({"request": request, "response": response}, ensure_ascii=False),
            encoding="utf-8",
        )
        (output / f"{name}-graph-replay.json").write_text(
            json.dumps({"input": "calculated_route_shape", "isSimulated": True, "result": trace},
                       ensure_ascii=False),
            encoding="utf-8",
        )
        result_summary.append({
            "case": name,
            "length_km": summary["length"],
            "time_s": summary["time"],
            "maneuvers": len(maneuvers),
            "graph_replay_edges": len(trace["edges"]),
        })

    if args.android_pack:
        write_android_pack(output, config, args.android_pack)
    print(json.dumps({"osm_sha256": digest, "routes": result_summary}, indent=2))


if __name__ == "__main__":
    main()
