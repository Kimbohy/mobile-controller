#ifndef TIRETY_NETWORK_H
#define TIRETY_NETWORK_H
#include <winsock2.h>
#include <windows.h>

typedef struct {
    IN_ADDR ip;
    WCHAR label[256];
    ULONG priority;
} Network;

#define MAX_NETWORKS 64
unsigned list_networks(Network networks[MAX_NETWORKS]);
SOCKET listen_on(IN_ADDR ip, HWND window, UINT message, unsigned *port);
#endif
