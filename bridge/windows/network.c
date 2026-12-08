#include "network.h"
#include <ws2tcpip.h>
#include <iphlpapi.h>
#include <stdlib.h>
#include <stdio.h>

static int compare_networks(const void *a, const void *b) {
    const Network *x = a, *y = b;
    if (x->priority != y->priority) return x->priority < y->priority ? -1 : 1;
    return wcscmp(x->label, y->label);
}

unsigned list_networks(Network networks[MAX_NETWORKS]) {
    ULONG size = 15000, rc;
    IP_ADAPTER_ADDRESSES *adapters = NULL;
    do {
        free(adapters);
        adapters = malloc(size);
        if (!adapters) return 0;
        rc = GetAdaptersAddresses(AF_INET, GAA_FLAG_SKIP_ANYCAST | GAA_FLAG_SKIP_MULTICAST |
                                  GAA_FLAG_SKIP_DNS_SERVER | GAA_FLAG_INCLUDE_GATEWAYS, NULL, adapters, &size);
    } while (rc == ERROR_BUFFER_OVERFLOW);
    unsigned count = 0;
    for (IP_ADAPTER_ADDRESSES *a = rc == NO_ERROR ? adapters : NULL; a; a = a->Next) {
        if (a->OperStatus != IfOperStatusUp || a->IfType == IF_TYPE_SOFTWARE_LOOPBACK) continue;
        for (IP_ADAPTER_UNICAST_ADDRESS *u = a->FirstUnicastAddress; u && count < MAX_NETWORKS; u = u->Next) {
            if (!u->Address.lpSockaddr || u->Address.lpSockaddr->sa_family != AF_INET ||
                u->DadState == IpDadStateDuplicate || u->DadState == IpDadStateTentative) continue;
            IN_ADDR ip = ((struct sockaddr_in *)u->Address.lpSockaddr)->sin_addr;
            unsigned first = ntohl(ip.s_addr) >> 24;
            if (!first || first == 127 || first >= 224) continue;
            WCHAR address[16];
            if (!InetNtopW(AF_INET, &ip, address, 16)) continue;
            Network *item = &networks[count++];
            item->ip = ip;
            item->priority = (a->FirstGatewayAddress ? 0 : 4) +
                             (a->IfType == IF_TYPE_IEEE80211 ? 0 : a->IfType == IF_TYPE_ETHERNET_CSMACD ? 1 : 2);
            swprintf(item->label, 256, L"%.210ls   (%ls)", a->FriendlyName ? a->FriendlyName : L"IPv4", address);
        }
    }
    free(adapters);
    qsort(networks, count, sizeof(*networks), compare_networks);
    return count;
}

SOCKET listen_on(IN_ADDR ip, HWND window, UINT message, unsigned *port) {
    SOCKET s = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (s == INVALID_SOCKET) return s;
    struct sockaddr_in local = {.sin_family = AF_INET, .sin_port = htons(9000), .sin_addr = ip};
    BOOL exclusive = TRUE;
    setsockopt(s, SOL_SOCKET, SO_EXCLUSIVEADDRUSE, (const char *)&exclusive, sizeof(exclusive));
    if (bind(s, (struct sockaddr *)&local, sizeof(local)) != 0) {
        local.sin_port = 0;
        if (bind(s, (struct sockaddr *)&local, sizeof(local)) != 0) goto failed;
    }
    int len = sizeof(local);
    if (getsockname(s, (struct sockaddr *)&local, &len) || WSAAsyncSelect(s, window, message, FD_READ)) goto failed;
    *port = ntohs(local.sin_port);
    return s;
failed:
    closesocket(s);
    return INVALID_SOCKET;
}
