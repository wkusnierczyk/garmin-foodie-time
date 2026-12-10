#!/usr/bin/env python3
"""A made-up phone: answers the face's request for the list, for the simulator.

    python3 tools/serve-list.py                     the demo's list, best first
    python3 tools/serve-list.py --state empty       no matches
    python3 tools/serve-list.py --age 20            a position fix 20 minutes old
    python3 tools/serve-list.py --once              print the payload and end

The simulator runs the face's background service on this computer, so 127.0.0.1 in
source/ListService.mc is this computer, as it is the phone for a watch. Run the face (make run),
then Simulation > Background Scheduled Event.

The venues are the browser demo's (design/demo/index.html): every one of them is fictional. The
ranking is design/DESIGN.md section 7's, at its default settings; the payload is section 5's.
"""
import argparse
import json
import math
import time
from http.server import BaseHTTPRequestHandler, HTTPServer

PORT = 17590
RESTAURANT, CAFE, BAR, BAKERY = 1, 2, 3, 4
# name, kind, x and y on the demo's map in metres (y grows south), rating times 10, reviews
VENUES = [
    ('Zum Goldenen Kessel', RESTAURANT, 300, 250, 46, 1240), ('Trattoria Ponte', RESTAURANT, 470, 395, 44, 680),
    ('Ramen Kaze', RESTAURANT, 345, 415, 47, 902), ('Kimchi House', RESTAURANT, 740, 250, 48, 156),
    ('Tiny Thai', RESTAURANT, 420, 560, 49, 38), ('Le Petit Coin', RESTAURANT, 160, 270, 44, 195),
    ('Röstwerk', CAFE, 330, 520, 47, 640), ('Café Brücke', CAFE, 695, 392, 43, 980),
    ('Kaffeekind', CAFE, 465, 132, 45, 370), ('Bar Nebel', BAR, 455, 268, 46, 410),
    ('Hopfenhaus', BAR, 150, 410, 44, 1320), ('The Quiet Owl', BAR, 720, 120, 48, 260),
    ('Cellar 9', BAR, 330, 612, 45, 98), ('Sauerteig & Co', BAKERY, 465, 470, 48, 520),
    ('Bäckerei Frei', BAKERY, 150, 140, 43, 300), ('Zopf Atelier', BAKERY, 730, 330, 45, 260),
]
PIN = (395, 330)
MIN_RATING, MIN_REVIEWS, RADIUS = 43, 50, 400
MOST, NAME_MAX = 8, 18


def ranked():
    """The venues that match from PIN, best first, as the payload's rows."""
    found = []
    for name, kind, x, y, rating, reviews in VENUES:
        dx, dy = x - PIN[0], y - PIN[1]
        distance = math.hypot(dx, dy)
        if rating < MIN_RATING or reviews < MIN_REVIEWS or distance > RADIUS:
            continue
        bayes = (rating / 10 * reviews + 4.0 * 100) / (reviews + 100)
        bearing = round(math.degrees(math.atan2(dx, -dy))) % 360
        short = name if len(name) <= NAME_MAX else name[:NAME_MAX - 1] + '…'
        found.append((bayes - 0.6 * distance / RADIUS, [kind, short, rating, reviews, round(distance), bearing]))
    return [row for _, row in sorted(found, key=lambda f: -f[0])]


def payload(state, age):
    rows = [] if state == 'empty' else ranked()
    sent = rows[:1] if state == 'one' else rows[:MOST]
    total = len(sent) if state == 'one' else len(rows)
    return {'v': 1, 't': int(time.time()) - 60 * age, 's': 1, 'r': RADIUS, 'n': total, 'l': sent}


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('--state', choices=['full', 'one', 'empty', 'malformed', 'error'], default='full')
    parser.add_argument('--age', type=int, default=0, help="the position fix's age, minutes")
    parser.add_argument('--port', type=int, default=PORT)
    parser.add_argument('--once', action='store_true', help='print the payload and end')
    args = parser.parse_args()

    def body():
        data = {'v': 1} if args.state == 'malformed' else payload(args.state, args.age)
        return json.dumps(data, ensure_ascii=False, separators=(',', ':')).encode()

    if args.once:
        print(body().decode())
        return

    class Phone(BaseHTTPRequestHandler):
        def do_GET(self):
            answer = body()
            self.send_response(500 if args.state == 'error' else 200)
            self.send_header('Content-Type', 'application/json; charset=utf-8')
            self.send_header('Content-Length', str(len(answer)))
            self.end_headers()
            self.wfile.write(answer)

    print(f'The list is at http://127.0.0.1:{args.port}/list; Ctrl-C ends.', flush=True)
    try:
        HTTPServer(('127.0.0.1', args.port), Phone).serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == '__main__':
    main()
