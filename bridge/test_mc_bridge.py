import socket
import threading
import unittest

import mc_bridge
from mc_bridge import BridgeCore, PING, PONG, find_port, forward_to_phone, parse_listen, serve

PHONE = ("192.168.1.50", 40000)


class BridgeCoreTest(unittest.TestCase):
    def setUp(self):
        self.midi = []
        self.core = BridgeCore(self.midi.append)

    def test_protocol_frames_match_the_android_app(self):
        # Doivent rester identiques à WifiProtocol.kt (testés côté Android aussi).
        self.assertEqual("f07d4d4301f7", PING.hex())
        self.assertEqual("f07d4d4302f7", PONG.hex())

    def test_a_ping_gets_a_pong_and_is_not_forwarded(self):
        self.assertEqual(PONG, self.core.on_datagram(PING, PHONE))
        self.assertEqual([], self.midi)

    def test_midi_is_forwarded_byte_for_byte_without_reply(self):
        cc = bytes([0xB0, 12, 64])
        self.assertIsNone(self.core.on_datagram(cc, PHONE))
        self.assertEqual([cc], self.midi)

    def test_several_messages_in_one_datagram_are_forwarded_together(self):
        data = bytes([0xB0, 12, 64, 0xB0, 13, 65])
        self.core.on_datagram(data, PHONE)
        self.assertEqual([data], self.midi)

    def test_unknown_control_frames_are_never_forwarded(self):
        self.assertIsNone(self.core.on_datagram(bytes([0xF0, 0x7D, 0x4D, 0x43, 0x09, 0xF7]), PHONE))
        self.assertEqual([], self.midi)

    def test_other_sysex_is_forwarded(self):
        data = bytes([0xF0, 0x43, 0x10, 0xF7])
        self.core.on_datagram(data, PHONE)
        self.assertEqual([data], self.midi)

    def test_an_empty_datagram_is_ignored(self):
        self.assertIsNone(self.core.on_datagram(b"", PHONE))
        self.assertEqual([], self.midi)

    def test_the_phone_address_is_remembered(self):
        self.assertIsNone(self.core.phone)
        self.core.on_datagram(PING, PHONE)
        self.assertEqual(PHONE, self.core.phone)

    def test_the_phone_address_follows_the_phone(self):
        self.core.on_datagram(PING, PHONE)
        self.core.on_datagram(PING, ("192.168.1.51", 40001))
        self.assertEqual(("192.168.1.51", 40001), self.core.phone)

    def test_allow_rejects_other_addresses(self):
        core = BridgeCore(self.midi.append, allowed_ip="192.168.1.50")
        self.assertIsNone(core.on_datagram(PING, ("10.0.0.9", 1234)))
        self.assertIsNone(core.on_datagram(bytes([0xB0, 1, 1]), ("10.0.0.9", 1234)))
        self.assertEqual([], self.midi)
        self.assertIsNone(core.phone)

    def test_allow_accepts_the_right_address(self):
        core = BridgeCore(self.midi.append, allowed_ip="192.168.1.50")
        self.assertEqual(PONG, core.on_datagram(PING, PHONE))

    def test_from_daw_needs_a_known_phone(self):
        self.assertIsNone(self.core.from_daw(bytes([0xB0, 12, 64])))

    def test_from_daw_returns_the_data_and_the_phone_address(self):
        self.core.on_datagram(PING, PHONE)
        self.assertEqual((bytes([0xB0, 12, 64]), PHONE), self.core.from_daw(bytes([0xB0, 12, 64])))

    def test_reserved_frames_from_the_daw_do_not_impersonate_a_heartbeat(self):
        self.core.on_datagram(PING, PHONE)
        self.assertIsNone(self.core.from_daw(PONG))

    def test_from_daw_ignores_empty_data(self):
        self.core.on_datagram(PING, PHONE)
        self.assertIsNone(self.core.from_daw(b""))


class HelpersTest(unittest.TestCase):
    def test_find_port_exact_match_first(self):
        self.assertEqual("Mobile Controller", find_port(["Mobile Controller 1", "Mobile Controller"], "Mobile Controller"))

    def test_find_port_by_substring_ignoring_case(self):
        self.assertEqual("loopMIDI Port mobile controller 3", find_port(["Autre", "loopMIDI Port mobile controller 3"], "Mobile Controller"))

    def test_find_port_none_when_absent(self):
        self.assertIsNone(find_port(["Autre"], "Mobile Controller"))

    def test_parse_listen(self):
        self.assertEqual(("0.0.0.0", 9000), parse_listen("0.0.0.0:9000"))
        self.assertEqual(("0.0.0.0", 9100), parse_listen(":9100"))
        self.assertEqual(("127.0.0.1", 1234), parse_listen("127.0.0.1:1234"))


class EndToEndTest(unittest.TestCase):
    """Vrais sockets UDP sur la boucle locale : un faux téléphone parle au pont."""

    def setUp(self):
        self.midi = []
        self.core = BridgeCore(self.midi.append)
        self.server = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.server.bind(("127.0.0.1", 0))
        self.addr = self.server.getsockname()
        self.stop = threading.Event()
        self.thread = threading.Thread(target=serve, args=(self.server, self.core, self.stop), daemon=True)
        self.thread.start()
        self.phone = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.phone.settimeout(2)

    def tearDown(self):
        self.stop.set()
        self.thread.join(timeout=2)
        self.server.close()
        self.phone.close()

    def test_ping_pong_over_udp(self):
        self.phone.sendto(PING, self.addr)
        data, _ = self.phone.recvfrom(2048)
        self.assertEqual(PONG, data)

    def test_midi_sent_by_the_phone_reaches_the_midi_side(self):
        self.phone.sendto(bytes([0xB0, 12, 100]), self.addr)
        for _ in range(100):
            if self.midi:
                break
            threading.Event().wait(0.02)
        self.assertEqual([bytes([0xB0, 12, 100])], self.midi)

    def test_midi_from_the_daw_reaches_the_phone(self):
        self.phone.sendto(PING, self.addr)
        self.phone.recvfrom(2048)  # pong : le pont connaît maintenant le téléphone
        self.assertTrue(forward_to_phone(self.server, self.core, bytes([0xB0, 12, 64])))
        data, _ = self.phone.recvfrom(2048)
        self.assertEqual(bytes([0xB0, 12, 64]), data)

    def test_forward_to_an_unknown_phone_is_refused(self):
        self.assertFalse(forward_to_phone(self.server, self.core, bytes([0xB0, 12, 64])))


if __name__ == "__main__":
    unittest.main()
