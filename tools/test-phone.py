#!/usr/bin/env python3
"""Test tools/phone.sh pick, which finds the phone make phone-install installs on, with no phone.

adb is replaced by a stub on PATH that plays the server from made-up lists: what it lists before a
restart, what it lists after one, and from which call of "adb devices" on a phone shows up. Every call
is recorded, and any call the stub does not know fails.

    tools/test-phone.py      (make test-phone, part of make check)

Needs sh and awk, as tools/phone.sh does. No Android SDK.
"""
import os
import stat
import subprocess
import tempfile
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PHONE = os.path.join(ROOT, 'tools', 'phone.sh')
WIFI = 'adb-R0AAAAAAAAA-aBcDeF._adb-tls-connect._tcp'
USB = '0123456789ABCDEF'

# The stub server. before.txt and after.txt hold "<serial>\t<state>" lines, listed before and after
# the first kill-server; late.txt, when there, holds lines added from the "adb devices" call whose
# number is in late-from.txt. connect adds its address to after.txt or before.txt, as adb would.
STUB = r'''#!/bin/sh
dir=$(dirname "$0")
echo "$*" >> "$dir/calls.txt"
if [ -f "$dir/restarted" ]; then list=$dir/after.txt; else list=$dir/before.txt; fi
case $1 in
  devices)
    n=$(( $(cat "$dir/devices-calls" 2>/dev/null || echo 0) + 1 )); echo $n > "$dir/devices-calls"
    echo "List of devices attached"
    cat "$list"
    if [ -f "$dir/late.txt" ] && [ "$n" -ge "$(cat "$dir/late-from.txt")" ]; then cat "$dir/late.txt"; fi
    echo
    ;;
  -s)
    [ "$3" = get-state ] || exit 99
    state=$(awk -F '\t' -v s="$2" '$1 == s { print $2 }' "$list")
    [ "$state" = device ] || { echo "error: device '$2' not found" >&2; exit 1; }
    echo device
    ;;
  kill-server) touch "$dir/restarted" ;;
  start-server) echo "* daemon started successfully" ;;
  connect)
    if [ -f "$dir/reachable" ]; then printf '%s\tdevice\n' "$2" >> "$list"; echo "connected to $2"
    else echo "failed to connect to $2"; fi
    ;;
  *) echo "unexpected adb $*" >&2; exit 99 ;;
esac
'''


class Pick(unittest.TestCase):

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.dir = self.temp.name
        path = os.path.join(self.dir, 'adb')
        with open(path, 'w') as f:
            f.write(STUB)
        os.chmod(path, os.stat(path).st_mode | stat.S_IEXEC)
        self.server([], [])

    def tearDown(self):
        self.temp.cleanup()

    def write(self, name, text):
        with open(os.path.join(self.dir, name), 'w') as f:
            f.write(text)

    def server(self, before, after, late=None, late_from=0, reachable=False):
        """What adb lists before a restart and after it, as (serial, state) pairs."""
        lines = lambda pairs: ''.join(f'{s}\t{state}\n' for s, state in pairs)
        self.write('before.txt', lines(before))
        self.write('after.txt', lines(after))
        if late:
            self.write('late.txt', lines(late))
            self.write('late-from.txt', str(late_from))
        if reachable:
            self.write('reachable', '')

    def pick(self, wait=0, want=None):
        env = dict(os.environ, PATH=self.dir + os.pathsep + os.environ['PATH'], PHONE_STEP='1')
        args = [PHONE, 'pick', str(wait)] + ([want] if want else [])
        run = subprocess.run(args, env=env, capture_output=True, text=True, timeout=30)
        return run.returncode, run.stdout, run.stderr

    def calls(self):
        with open(os.path.join(self.dir, 'calls.txt')) as f:
            return f.read().splitlines()

    def test_one_phone_on_usb(self):
        self.server([(USB, 'device')], [])
        self.assertEqual(self.pick(), (0, USB + '\n', ''))
        self.assertNotIn('kill-server', self.calls())

    def test_a_phone_on_wifi_and_an_emulator(self):
        self.server([('emulator-5554', 'device'), (WIFI, 'device')], [])
        self.assertEqual(self.pick()[:2], (0, WIFI + '\n'))

    def test_a_restart_brings_the_wifi_phone_back(self):
        self.server([], [(WIFI, 'device')])
        code, out, err = self.pick()
        self.assertEqual((code, out), (0, WIFI + '\n'))
        self.assertIn('restarting adb', err)
        self.assertEqual(self.calls().count('kill-server'), 1)

    def test_a_phone_that_shows_up_while_waiting(self):
        self.server([], [], late=[(USB, 'device')], late_from=3)
        self.assertEqual(self.pick(wait=5)[:2], (0, USB + '\n'))
        self.assertEqual(self.calls().count('kill-server'), 1)

    def test_no_phone_restarts_once_and_gives_up(self):
        self.server([('emulator-5554', 'device')], [('emulator-5554', 'device')])
        code, out, err = self.pick(wait=2)
        self.assertEqual((code, out), (1, ''))
        self.assertIn('No phone answered', err)
        self.assertEqual(self.calls().count('kill-server'), 1)

    def test_a_phone_that_waits_to_be_allowed(self):
        self.server([(USB, 'unauthorized')], [(USB, 'unauthorized')])
        code, out, err = self.pick()
        self.assertEqual((code, out), (1, ''))
        self.assertIn('allow debugging on its screen: ' + USB, err)

    def test_two_phones_need_a_choice(self):
        self.server([(USB, 'device'), (WIFI, 'device')], [])
        code, out, err = self.pick()
        self.assertEqual((code, out), (1, ''))
        self.assertIn('PHONE=', err)
        self.assertIn(USB, err)
        self.assertIn(WIFI, err)
        self.assertNotIn('kill-server', self.calls())

    def test_the_phone_asked_for(self):
        self.server([(USB, 'device'), (WIFI, 'device')], [])
        self.assertEqual(self.pick(want=WIFI)[:2], (0, WIFI + '\n'))

    def test_the_phone_asked_for_is_not_another_one(self):
        self.server([(USB, 'device')], [(USB, 'device')])
        self.assertEqual(self.pick(want=WIFI)[:2], (1, ''))

    def test_an_address_is_connected(self):
        self.server([], [], reachable=True)
        self.assertEqual(self.pick(want='192.0.2.7:41234')[:2], (0, '192.0.2.7:41234\n'))
        self.assertIn('connect 192.0.2.7:41234', self.calls())
        self.assertNotIn('kill-server', self.calls())

    def test_an_address_is_connected_again_after_the_restart(self):
        self.server([], [])
        # Reachable only once the server has restarted: the stub's connect adds to after.txt then.
        with open(os.path.join(self.dir, 'adb')) as f:
            stub = f.read()
        self.write('adb', stub.replace('if [ -f "$dir/reachable" ]',
                                       'if [ -f "$dir/reachable" ] || [ -f "$dir/restarted" ]'))
        code, out, _ = self.pick(want='192.0.2.7:41234')
        self.assertEqual((code, out), (0, '192.0.2.7:41234\n'))
        self.assertEqual(self.calls().count('connect 192.0.2.7:41234'), 2)

    def test_usage(self):
        env = dict(os.environ, PATH=self.dir + os.pathsep + os.environ['PATH'])
        run = subprocess.run([PHONE, 'pick'], env=env, capture_output=True, text=True)
        self.assertEqual(run.returncode, 2)
        self.assertFalse(os.path.exists(os.path.join(self.dir, 'calls.txt')))


if __name__ == '__main__':
    unittest.main()
