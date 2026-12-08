#define WIN32_LEAN_AND_MEAN
#include "network.h"
#include "loopback.h"
#include "midi.h"
#include "vendor/qrcodegen.h"
#include <ws2tcpip.h>
#include <mmsystem.h>
#include <stdio.h>
#include <string.h>
#include <wchar.h>

#define UDP_READ (WM_APP + 1)
#define NET_SELECT 100
#define QR_VERSION 5
static HWND window, combo, status, routing;
static HFONT regular, heading;
static unsigned dpi = 96;
static HINSTANCE instance;
static Network networks[MAX_NETWORKS];
static unsigned count, port;
static IN_ADDR selected;
static SOCKET udp = INVALID_SOCKET;
static struct sockaddr_in phone;
static ULONGLONG last_ping, next_network_check, next_midi_check, next_creation;
static HMIDIOUT midi_out;
static HMIDIIN midi_in;
static HANDLE creation;
static bool legacy, qr_available;
static uint8_t qr[qrcodegen_BUFFER_LEN_FOR_VERSION(QR_VERSION)];
static const uint8_t ping[] = {0xf0, 0x7d, 0x4d, 0x43, 1, 0xf7};
static const uint8_t pong[] = {0xf0, 0x7d, 0x4d, 0x43, 2, 0xf7};

static int px(int value) { return MulDiv(value, dpi, 96); }

static void label(HWND control, const wchar_t *value) {
    wchar_t old[512];
    GetWindowTextW(control, old, 512);
    if (wcscmp(old, value)) SetWindowTextW(control, value);
}

static void update_status(void) {
    const wchar_t *state;
    if (!count) state = L"Aucun réseau IPv4 actif. Connectez le PC au réseau du téléphone.";
    else if (!qr_available) state = L"Impossible d’ouvrir le port UDP de cette interface.";
    else if (!midi_out) state = creation ? L"Ouverture du port MIDI de Windows…" : L"Port MIDI indisponible.";
    else state = last_ping ? L"Téléphone connecté." : L"En attente du téléphone.";
    label(status, state);
    const wchar_t *hint;
    if (midi_out)
        hint = legacy ? L"Dans votre logiciel musical : entrée Tirety Out, sortie Tirety In."
                      : L"Dans votre logiciel musical, choisissez Tirety en entrée et en sortie MIDI.";
    else if (creation) hint = L"Recherche de la boucle MIDI native…";
    else hint = L"Activez Windows MIDI Services ou ouvrez deux ports virtuels nommés Tirety Out et Tirety In.";
    label(routing, hint);
}

static void select_network(unsigned index) {
    if (udp != INVALID_SOCKET) closesocket(udp);
    selected.s_addr = 0;
    udp = INVALID_SOCKET;
    last_ping = 0;
    qr_available = false;
    if (index < count) {
        selected = networks[index].ip;
        udp = listen_on(selected, window, UDP_READ, &port);
        char ip[16], uri[72];
        if (udp != INVALID_SOCKET && InetNtopA(AF_INET, &selected, ip, sizeof(ip))) {
            snprintf(uri, sizeof(uri), "tirety://bridge/v1/%s/%u", ip, port);
            uint8_t temp[sizeof(qr)];
            qr_available = qrcodegen_encodeText(uri, temp, qr, qrcodegen_Ecc_MEDIUM, 1,
                                                QR_VERSION, qrcodegen_Mask_AUTO, true);
        }
    }
    InvalidateRect(window, NULL, TRUE);
    update_status();
}

static void refresh_networks(void) {
    Network available[MAX_NETWORKS];
    unsigned found = list_networks(available);
    bool changed = found != count;
    for (unsigned i = 0; !changed && i < found; ++i)
        changed = available[i].ip.s_addr != networks[i].ip.s_addr || wcscmp(available[i].label, networks[i].label);
    if (!changed && (udp != INVALID_SOCKET || !found)) return;
    unsigned index = 0;
    SendMessageW(combo, CB_RESETCONTENT, 0, 0);
    for (unsigned i = 0; i < found; ++i) {
        networks[i] = available[i];
        SendMessageW(combo, CB_ADDSTRING, 0, (LPARAM)available[i].label);
        if (available[i].ip.s_addr == selected.s_addr) index = i;
    }
    count = found;
    if (found) SendMessageW(combo, CB_SETCURSEL, index, 0);
    EnableWindow(combo, found > 1);
    if (!found || selected.s_addr != networks[index].ip.s_addr || udp == INVALID_SOCKET) select_network(index);
}

static int output_port(const wchar_t *name) {
    MIDIOUTCAPSW caps;
    for (UINT i = 0; i < midiOutGetNumDevs(); ++i)
        if (!midiOutGetDevCapsW(i, &caps, sizeof(caps)) && wcsstr(caps.szPname, name)) return (int)i;
    return -1;
}

static int input_port(const wchar_t *name) {
    MIDIINCAPSW caps;
    for (UINT i = 0; i < midiInGetNumDevs(); ++i)
        if (!midiInGetDevCapsW(i, &caps, sizeof(caps)) && wcsstr(caps.szPname, name)) return (int)i;
    return -1;
}

static void close_midi(void) {
    if (midi_in) {
        midiInStop(midi_in);
        midiInClose(midi_in);
        midi_in = NULL;
    }
    if (midi_out) {
        midiOutClose(midi_out);
        midi_out = NULL;
    }
    last_ping = 0;
}

static void check_midi(ULONGLONG now) {
    if (creation && WaitForSingleObject(creation, 0) == WAIT_OBJECT_0) {
        CloseHandle(creation);
        creation = NULL;
    }
    if (midi_out) {
        if (output_port(legacy ? L"Tirety Out" : L"Tirety Bridge") < 0 ||
            input_port(legacy ? L"Tirety In" : L"Tirety Bridge") < 0) close_midi();
        else return;
    }
    int out = output_port(L"Tirety Bridge"), in = input_port(L"Tirety Bridge");
    legacy = out < 0 || in < 0;
    if (legacy) {
        if (!creation && now >= next_creation) {
            creation = CreateThread(NULL, 0, create_loopback, NULL, 0, NULL);
            next_creation = now + 30000;
        }
        out = output_port(L"Tirety Out");
        in = input_port(L"Tirety In");
    }
    if (out < 0 || in < 0) return;
    if (midiOutOpen(&midi_out, out, 0, 0, CALLBACK_NULL) != MMSYSERR_NOERROR) return;
    if (midiInOpen(&midi_in, in, (DWORD_PTR)window, 0, CALLBACK_WINDOW) != MMSYSERR_NOERROR ||
        midiInStart(midi_in) != MMSYSERR_NOERROR) close_midi();
}

static void send_control(uint32_t packed) {
    if (midi_out && midiOutShortMsg(midi_out, packed) != MMSYSERR_NOERROR) close_midi();
}

static void receive_udp(void) {
    uint8_t packet[65507];
    struct sockaddr_in from;
    int len = sizeof(from);
    int n = recvfrom(udp, (char *)packet, sizeof(packet), 0, (struct sockaddr *)&from, &len);
    if (n <= 0 || !midi_out) return;
    if (last_ping && (from.sin_addr.s_addr != phone.sin_addr.s_addr || from.sin_port != phone.sin_port)) return;
    if (n == sizeof(ping) && !memcmp(packet, ping, sizeof(ping))) {
        last_ping = GetTickCount64();
        phone = from;
        sendto(udp, (const char *)pong, sizeof(pong), 0, (struct sockaddr *)&phone, sizeof(phone));
        update_status();
    } else if (last_ping && !(n >= 4 && !memcmp(packet, ping, 4))) {
        forward_controls(packet, (size_t)n, send_control);
    }
}

static void paint_qr(HDC dc) {
    int box = px(224), x = px(138), y = px(85);
    RECT background = {x,y,x + box,y + box};
    FillRect(dc, &background, GetStockObject(WHITE_BRUSH));
    if (!qr_available) return;
    int modules = qrcodegen_getSize(qr), scale = box / (modules + 8);
    x += (box - modules * scale) / 2;
    y += (box - modules * scale) / 2;
    for (int row = 0; row < modules; ++row) {
        for (int col = 0; col < modules; ++col) {
            if (!qrcodegen_getModule(qr, col, row)) continue;
            RECT cell = {x+col*scale, y+row*scale, x+(col+1)*scale, y+(row+1)*scale};
            FillRect(dc, &cell, GetStockObject(BLACK_BRUSH));
        }
    }
}

static HWND child(const wchar_t *type, const wchar_t *value, DWORD flags,
                  int x, int y, int width, int height, int id, HFONT font) {
    HWND control = CreateWindowW(type, value, WS_CHILD|WS_VISIBLE|flags, px(x), px(y), px(width),
                                 px(height), window, (HMENU)(UINT_PTR)id, instance, NULL);
    SendMessageW(control, WM_SETFONT, (WPARAM)font, TRUE);
    return control;
}

static LRESULT CALLBACK handle_message(HWND hwnd, UINT msg, WPARAM w, LPARAM l) {
    switch (msg) {
    case WM_CREATE:
        window = hwnd;
        regular = CreateFontW(-px(16),0,0,0,FW_NORMAL,0,0,0,DEFAULT_CHARSET,0,0,CLEARTYPE_QUALITY,0,L"Segoe UI");
        heading = CreateFontW(-px(30),0,0,0,FW_SEMIBOLD,0,0,0,DEFAULT_CHARSET,0,0,CLEARTYPE_QUALITY,0,L"Segoe UI");
        child(L"STATIC",L"Tirety",SS_CENTER,16,12,468,42,0,heading);
        child(L"STATIC",L"Scannez ce QR code depuis l’application Android.",SS_CENTER,12,55,476,25,0,regular);
        child(L"STATIC",L"Réseau du PC",0,24,323,146,22,0,regular);
        combo = child(L"COMBOBOX",L"",CBS_DROPDOWNLIST|WS_TABSTOP|WS_VSCROLL,24,349,452,200,NET_SELECT,regular);
        status = child(L"STATIC",L"",0,24,401,452,43,0,regular);
        routing = child(L"STATIC",L"",0,24,450,452,62,0,regular);
        child(L"STATIC",L"Créé par Finoana Lovatiana RABARIJAONA",SS_CENTER,12,517,476,24,0,regular);
        SetTimer(hwnd, 1, 250, NULL);
        refresh_networks();
        check_midi(GetTickCount64());
        update_status();
        return 0;
    case WM_COMMAND:
        if (LOWORD(w) == NET_SELECT && HIWORD(w) == CBN_SELCHANGE)
            select_network((unsigned)SendMessageW(combo, CB_GETCURSEL, 0, 0));
        return 0;
    case WM_TIMER: {
        ULONGLONG now = GetTickCount64();
        if (last_ping && now - last_ping >= 3000) last_ping = 0;
        if (now >= next_network_check) { refresh_networks(); next_network_check = now + 5000; }
        if (now >= next_midi_check) { check_midi(now); next_midi_check = now + 2000; }
        update_status();
        return 0;
    }
    case UDP_READ:
        if ((SOCKET)w == udp && !WSAGETSELECTERROR(l)) receive_udp();
        return 0;
    case MM_MIM_DATA:
        if ((HMIDIIN)w == midi_in && last_ping && udp != INVALID_SOCKET && (l & 0xf0) == 0xb0) {
            uint8_t cc[] = {(uint8_t)l, (l >> 8) & 127, (l >> 16) & 127};
            sendto(udp, (const char *)cc, sizeof(cc), 0, (struct sockaddr *)&phone, sizeof(phone));
        }
        return 0;
    case WM_PAINT: {
        PAINTSTRUCT paint;
        HDC dc = BeginPaint(hwnd, &paint);
        paint_qr(dc);
        EndPaint(hwnd, &paint);
        return 0;
    }
    case WM_DESTROY:
        KillTimer(hwnd, 1);
        close_midi();
        if (udp != INVALID_SOCKET) closesocket(udp);
        if (creation) CloseHandle(creation);
        DeleteObject(heading);
        DeleteObject(regular);
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(hwnd, msg, w, l);
}

int WINAPI wWinMain(HINSTANCE app, HINSTANCE prev, PWSTR args, int show) {
    (void)prev; (void)args;
    instance = app;
    HANDLE guard = CreateMutexW(NULL, FALSE, L"Local\\TiretyMidiBridge");
    if (guard && GetLastError() == ERROR_ALREADY_EXISTS) {
        HWND existing = FindWindowW(L"TiretyMidiBridge", NULL);
        if (existing) { ShowWindow(existing, SW_RESTORE); SetForegroundWindow(existing); }
        CloseHandle(guard);
        return 0;
    }
    WSADATA ws;
    if (WSAStartup(MAKEWORD(2,2), &ws)) {
        MessageBoxW(NULL, L"Windows ne peut pas ouvrir le réseau.", L"Tirety", MB_ICONERROR);
        return 1;
    }
    HDC screen = GetDC(NULL);
    dpi = GetDeviceCaps(screen, LOGPIXELSX);
    ReleaseDC(NULL, screen);
    WNDCLASSW wc = {.lpfnWndProc=handle_message, .hInstance=app, .lpszClassName=L"TiretyMidiBridge",
                    .hIcon=LoadIconW(app, MAKEINTRESOURCEW(1)), .hCursor=LoadCursorW(NULL, IDC_ARROW),
                    .hbrBackground=(HBRUSH)(COLOR_BTNFACE+1)};
    DWORD style = WS_OVERLAPPED|WS_CAPTION|WS_SYSMENU|WS_MINIMIZEBOX;
    RECT rect = {0,0,px(500),px(554)};
    AdjustWindowRect(&rect, style, FALSE);
    if (!RegisterClassW(&wc) || !CreateWindowW(wc.lpszClassName, L"Tirety · Pont MIDI", style,
        CW_USEDEFAULT, CW_USEDEFAULT, rect.right-rect.left, rect.bottom-rect.top, NULL, NULL, app, NULL)) return 1;
    ShowWindow(window, show);
    MSG msg;
    while (GetMessageW(&msg, NULL, 0, 0) > 0) {
        if (!IsDialogMessageW(window, &msg)) { TranslateMessage(&msg); DispatchMessageW(&msg); }
    }
    WSACleanup();
    if (guard) CloseHandle(guard);
    return 0;
}
