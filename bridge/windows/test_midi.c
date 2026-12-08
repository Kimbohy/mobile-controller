#include "midi.h"
#include <assert.h>

static uint32_t received[4];
static size_t count;
static void collect(uint32_t packed) {
    assert(count < 4);
    received[count++] = packed;
}

int main(void) {
    const uint8_t data[] = {
        0xb1, 12, 0xf8, 100, 13, 127, 0xf0, 0x7d, 2, 3, 0xf7,
        1, 2, 0x90, 60, 100, 0xbf, 1, 2, 0xb0, 7
    };
    forward_controls(data, sizeof(data), collect);
    assert(count == 3 && received[0] == 0x640cb1 && received[1] == 0x7f0db1 && received[2] == 0x0201bf);
    const uint8_t incomplete[] = {100};
    forward_controls(incomplete, sizeof(incomplete), collect);
    assert(count == 3);
    return 0;
}
