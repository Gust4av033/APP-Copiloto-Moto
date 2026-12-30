# /// script
# requires-python = ">=3.12"
# dependencies = ["pyvalhalla==3.6.3"]
# ///
"""Serve the APP route contract on loopback from an existing Valhalla graph."""

import argparse
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import math
from pathlib import Path

import valhalla


MAX_REQUEST_BYTES = 4_096
MAX_RESPONSE_BYTES = 2_000_000


def route_request(data):
    if not isinstance(data, dict) or data.get("costing") != "motorcycle":
        raise ValueError("Expected a motorcycle request")
    locations = data.get("locations")
    if not isinstance(locations, list) or len(locations) != 2:
        raise ValueError("Expected two locations")
    points = []
    for location in locations:
        if not isinstance(location, dict):
            raise ValueError("Invalid location")
        point = {"type": "break"}
        for name, limit in (("lat", 90), ("lon", 180)):
            value = location.get(name)
            if (type(value) not in (int, float) or not -limit <= value <= limit
                    or not math.isfinite(value)):
                raise ValueError("Invalid coordinates")
            point[name] = value
        points.append(point)
    return {
        "locations": points,
        "costing": "motorcycle",
        "units": "kilometers",
        "language": "es-ES",
        "shape_format": "polyline6",
        "directions_type": "instructions",
    }


def make_handler(actor):
    class RouteHandler(BaseHTTPRequestHandler):
        timeout = 5

        def log_message(self, format, *args):
            # Keep request URLs, addresses, and payloads out of the lab server logs.
            pass

        def send_json(self, status, value):
            body = json.dumps(value, ensure_ascii=False).encode("utf-8")
            if len(body) > MAX_RESPONSE_BYTES:
                status, body = 503, b'{"error":"Response too large"}'
            self.send_response(status)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(body)

        def do_POST(self):
            if self.path != "/route":
                self.send_json(404, {"error": "Route endpoint not found"})
                return
            if self.headers.get_content_type() != "application/json" or self.headers.get("Transfer-Encoding"):
                self.send_json(415, {"error": "Expected a bounded JSON body"})
                return
            try:
                length = int(self.headers.get("Content-Length", "0"))
                if not 0 < length <= MAX_REQUEST_BYTES:
                    self.send_json(413, {"error": "Invalid request size"})
                    return
                request = route_request(json.loads(self.rfile.read(length)))
            except (ValueError, TimeoutError):
                self.send_json(400, {"error": "Invalid route request"})
                return
            try:
                route = actor.route(request)
            except RuntimeError as error:
                # The 3.6.3 Python binding supplies native coverage errors as text.
                if str(error) in ("No suitable edges near location", "No path could be found for input"):
                    self.send_json(400, {"error_code": 442, "error": "No motorcycle route in this graph"})
                else:
                    self.send_json(503, {"error": "Route engine unavailable"})
                return
            self.send_json(200, route)

    return RouteHandler


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("config", type=Path, help="valhalla.json from local_route_probe.py")
    parser.add_argument("--port", type=int, default=8002)
    args = parser.parse_args()

    config = json.loads(args.config.read_text(encoding="utf-8"))
    config["mjolnir"].pop("tile_url", None)
    config["mjolnir"].pop("traffic_extract", None)
    for section in config.values():
        if isinstance(section, dict) and isinstance(section.get("logging"), dict):
            section["logging"]["type"] = ""
    config.setdefault("logging", {})["type"] = ""
    actor = valhalla.Actor(config)
    with HTTPServer(("127.0.0.1", args.port), make_handler(actor)) as server:
        print(f"Valhalla local HTTP lab: http://127.0.0.1:{server.server_port}/route", flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass


if __name__ == "__main__":
    main()
