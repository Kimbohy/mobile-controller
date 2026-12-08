#ifndef TIRETY_MIDI_H
#define TIRETY_MIDI_H
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

typedef void (*CcReceiver)(uint32_t message);
void forward_controls(const uint8_t *data, size_t size, CcReceiver receive);
#endif
