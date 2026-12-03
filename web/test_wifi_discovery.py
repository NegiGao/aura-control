"""Regression tests for AURA USB-to-Wi-Fi discovery; no device access."""
import subprocess
import unittest
from unittest.mock import Mock, patch

import server


PUCK = "PUCKTEST123"
IP = "192.0.2.253"
TLS = f"{IP}:37257"
LEGACY = f"{IP}:5555"
ALIAS = f"adb-{PUCK}-TestAlias._adb-tls-connect._tcp"
WLAN1 = (
    "7: tun0    inet 198.51.100.2/24 scope global tun0\n"
    "18: wlan0    inet 169.254.200.3/16 scope global wlan0\n"
    f"19: wlan1    inet {IP}/24 brd 192.0.2.255 scope global wlan1\n"
)
MDNS = (
    "List of discovered mdns services\n"
    f"adb-{PUCK}-pair\t_adb-tls-pairing._tcp\t{IP}:41111\n"
    f"adb-{PUCK}DIFFERENT-other\t_adb-tls-connect._tcp\t192.0.2.251:38383\n"
    f"adb-{PUCK}-bad\t_adb-tls-connect._tcp\t{IP}:99999\n"
    f"adb-{PUCK}-TestAlias\t_adb-tls-connect._tcp\t{TLS}\n"
)


class WifiDiscoveryTest(unittest.TestCase):
    def setUp(self):
        self.has_usb = True
        self.connected = {}
        self.authorized = {}
        self.commands = []
        self.wlan_addresses = WLAN1
        self.mdns = ""
        self.tcp_port = ""
        state = dict(
            streams={}, recoveries={}, verified_wireless={}, wireless_error="",
            wireless_bootstrap_attempts=set(), wireless_retry_after={}, preferred_wireless=None,
        )
        self.enterContext(patch.multiple(server, **state))
        self.enterContext(patch.object(server.subprocess, "run", side_effect=self.adb))
        self.enterContext(patch.object(server.monitor_stop, "wait"))

    def adb(self, args, **kwargs):
        self.assertEqual(args[0], str(server.ADB))
        command = tuple(args[1:])
        self.commands.append(command)
        returncode, output = 0, ""
        if command == ("devices", "-l"):
            devices = [PUCK] if self.has_usb else []
            devices.extend(self.connected)
            output = "List of devices attached\n" + "".join(
                f"{target} device {'usb:1 ' if target == PUCK else ''}model:Android_XR_Puck\n"
                for target in devices
            )
        elif command == ("mdns", "services"):
            output = self.mdns
        elif command[0] == "connect":
            if command[1] in self.authorized:
                self.connected[command[1]] = self.authorized[command[1]]
                output = f"connected to {command[1]}"
            else:
                output = "failed to connect"
        elif command[0] == "-s":
            target, request = command[1], command[2:]
            identity = self.connected.get(target) if target != PUCK else PUCK if self.has_usb else None
            if request == ("get-state",):
                returncode, output = (0, "device") if identity else (1, "")
            elif request == ("shell", "getprop", "ro.serialno"):
                returncode, output = (0, identity) if identity else (1, "")
            elif request == ("shell", "getprop", "service.adb.tcp.port"):
                output = self.tcp_port
            elif request[:1] == ("shell",) and "ip" in request and "addr" in request:
                self.assertEqual(target, PUCK)
                # Older builds issue an explicit interface query and see no wlan0 IPv4.
                output = "" if "wlan0" in request else self.wlan_addresses
            elif request[:1] == ("shell",) and "ip" in request and "route" in request:
                output = f"default via 192.0.2.1 dev wlan1 src {IP}\n"
            elif request == ("tcpip", "5555"):
                self.tcp_port = "5555"
            else:
                self.fail(f"unexpected ADB request: {command}")
        else:
            self.fail(f"unexpected ADB command: {command}")
        return subprocess.CompletedProcess(args, returncode, output, "")

    def test_wlan1_selected_when_wlan0_has_no_usable_ipv4(self):
        self.assertEqual(server.device_wifi_ips(PUCK), [IP])
        self.wlan_addresses = "7: tun0 inet 198.51.100.2/24 scope global tun0\n"
        self.assertEqual(server.device_wifi_ips(PUCK), [])

    def test_usb_discovery_selects_exact_puck_tls_and_checks_serial(self):
        self.mdns = MDNS
        self.authorized[TLS] = PUCK
        server.wireless_error = "previous failure"
        self.assertEqual(server.ensure_wireless(), (PUCK, TLS))
        self.assertEqual([args for args in self.commands if args[0] == "connect"], [("connect", TLS)])
        self.assertIn(("-s", TLS, "shell", "getprop", "ro.serialno"), self.commands)
        self.assertEqual(server.verified_wireless[TLS]["serial"], PUCK)
        self.assertEqual(server.wireless_error, "")
        self.assertFalse(any("tcpip" in args for args in self.commands))

    def test_discovered_endpoint_with_a_different_physical_serial_is_not_used(self):
        self.mdns = MDNS
        self.authorized[TLS] = "WRONG-PUCK"
        self.assertEqual(server.ensure_wireless(), (PUCK, None))
        self.assertIn(("connect", TLS), self.commands)
        self.assertNotIn(TLS, server.verified_wireless)
        self.assertIsNone(server.preferred_wireless)

    def test_legacy_failure_does_not_restart_a_puck_casting_over_usb(self):
        server.streams["1"] = {
            "serial": PUCK, "physical_serial": PUCK,
            "connection": "usb", "process": Mock(poll=Mock(return_value=None)),
        }
        self.assertEqual(server.ensure_wireless(), (PUCK, None))
        self.assertIn(("connect", LEGACY), self.commands)
        self.assertFalse(any("tcpip" in args for args in self.commands))
        self.assertEqual(server.connection_state(), (PUCK, []))

    def test_existing_legacy_endpoint_still_works(self):
        self.authorized[LEGACY] = PUCK
        self.assertEqual(server.ensure_wireless(), (PUCK, LEGACY))
        self.assertFalse(any("tcpip" in args for args in self.commands))

    def test_tries_all_wlan_addresses_with_the_current_tcp_port(self):
        stale_ip = "192.0.2.249"
        self.wlan_addresses = WLAN1.replace("169.254.200.3/16", f"{stale_ip}/24")
        self.tcp_port = "56555"
        target = f"{IP}:{self.tcp_port}"
        self.authorized[target] = PUCK
        self.assertEqual(server.ensure_wireless(), (PUCK, target))
        self.assertEqual([args for args in self.commands if args[0] == "connect"], [
            ("connect", f"{stale_ip}:{self.tcp_port}"), ("connect", target),
        ])
        self.assertFalse(any("tcpip" in args for args in self.commands))

    def test_usb_bootstrap_does_not_keep_restarting_adbd(self):
        for address in (IP, "192.0.2.249"):
            self.tcp_port = ""
            self.wlan_addresses = WLAN1.replace(IP, address)
            self.assertEqual(server.ensure_wireless(), (PUCK, None))
        self.assertEqual([args for args in self.commands if "tcpip" in args], [
            ("-s", PUCK, "tcpip", "5555"),
        ])

    def test_automatic_discovery_off_does_not_scan_new_puck(self):
        self.mdns = MDNS
        self.authorized[TLS] = PUCK
        server.ensure_wireless(discover=False)
        self.assertEqual(server.verified_wireless, {})
        self.assertFalse(any(args[0] in {"mdns", "connect"} or "tcpip" in args for args in self.commands))

    def test_wifi_recovery_rediscovers_the_same_puck_on_changed_endpoint(self):
        self.has_usb = False
        old_address = "192.0.2.250:37777"
        server.remember_wireless(old_address, PUCK)
        self.mdns = MDNS
        self.authorized[TLS] = PUCK
        self.assertEqual(server.recovery_target(PUCK, prefer_usb=False), TLS)
        self.assertNotIn(old_address, server.verified_wireless)
        self.assertEqual(server.verified_wireless[TLS]["serial"], PUCK)
        self.assertIn(("-s", TLS, "shell", "getprop", "ro.serialno"), self.commands)

    def test_adb_tls_alias_is_classified_as_wireless(self):
        self.connected[ALIAS] = PUCK
        self.connected["emulator-5554"] = "EMULATOR"
        self.assertEqual(server.connection_state(), (PUCK, [ALIAS]))
        wifi = next(device for device in server.device_choices() if device["serial"] == ALIAS)
        self.assertEqual((wifi["transport"], wifi["physical_serial"]), ("wireless", PUCK))


if __name__ == "__main__":
    unittest.main()
