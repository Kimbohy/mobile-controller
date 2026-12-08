#ifndef TIRETY_LOOPBACK_H
#define TIRETY_LOOPBACK_H
#include <windows.h>

/* Safe to start on a worker thread. The UI discovers the resulting WinMM devices. */
DWORD WINAPI create_loopback(void *unused);
#endif
