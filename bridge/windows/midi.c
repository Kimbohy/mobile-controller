#include "midi.h"

/* Each UDP packet is independent. Follow running status for channel messages,
   ignore realtime interleaving, and never pass a SysEx payload on as CC data. */
void forward_controls(const uint8_t *data, size_t size, CcReceiver receive) {
    unsigned status = 0, remaining = 0, controller = 0;
    for (size_t i = 0; i < size; ++i) {
        unsigned byte = data[i];
        if (byte >= 0xf8) continue;
        if (byte & 0x80) {
            status = byte < 0xf0 ? byte : 0;
            remaining = 0;
            continue;
        }
        if ((status & 0xf0) != 0xb0) continue;
        if (remaining == 0) {
            controller = byte;
            remaining = 1;
        } else {
            receive(status | (controller << 8) | (byte << 16));
            remaining = 0;
        }
    }
}
