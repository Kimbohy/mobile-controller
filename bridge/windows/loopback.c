#include "loopback.h"
#include <objbase.h>

/* The two interfaces used here follow Microsoft's WindowsMidiServices.idl.
   Loading the in-box COM transport lets the same EXE also run on older Windows. */
typedef struct Transport Transport;
typedef struct Configuration Configuration;

struct Transport {
    const struct {
        IUnknownVtbl unknown;
        HRESULT (STDMETHODCALLTYPE *Activate)(Transport *, REFIID, void **);
    } *methods;
};
struct Configuration {
    const struct {
        IUnknownVtbl unknown;
        HRESULT (STDMETHODCALLTYPE *Initialize)(Configuration *, GUID, void *, void *);
        HRESULT (STDMETHODCALLTYPE *UpdateConfiguration)(Configuration *, LPCWSTR, LPWSTR *);
        HRESULT (STDMETHODCALLTYPE *Shutdown)(Configuration *);
    } *methods;
};

static const CLSID service_class = {0x2ba15e4e,0x5417,0x4a66,{0x85,0xb8,0x2b,0x22,0x60,0xef,0xbc,0x84}};
static const IID transport_interface = {0xea264200,0x3328,0x49e5,{0x88,0x15,0x73,0x64,0x9a,0x87,0x48,0xbe}};
static const IID config_interface = {0xf19dd642,0x1809,0x4497,{0x9e,0xee,0xf2,0x30,0xb1,0x1b,0xd6,0xfb}};
static const GUID loop_transport = {0x942bf02d,0x93c0,0x4ea8,{0xb0,0x3e,0xd5,0x11,0x56,0xca,0x75,0xe1}};

/* A stable association ID lets Windows and the DAW retain the same port identity. */
static const wchar_t create_pair[] =
    L"{\"endpointTransportPluginSettings\":{\"{942BF02D-93C0-4EA8-B03E-D51156CA75E1}\":{"
    L"\"create\":{\"{508353B3-FCDD-4E02-A941-8B4BB9EB4343}\":{"
    L"\"endpointA\":{\"name\":\"Tirety Bridge\",\"description\":\"Tirety UDP bridge\","
    L"\"uniqueIdentifier\":\"TiretyBridge\",\"umpOnly\":false},"
    L"\"endpointB\":{\"name\":\"Tirety\",\"description\":\"Tirety DAW port\","
    L"\"uniqueIdentifier\":\"TiretyDAW\",\"umpOnly\":false}}}}}}";

DWORD WINAPI create_loopback(void *unused) {
    (void)unused;
    if (FAILED(CoInitializeEx(NULL, COINIT_MULTITHREADED))) return 1;
    Transport *service = NULL;
    HRESULT hr = CoCreateInstance(&service_class, NULL, CLSCTX_INPROC_SERVER,
                                  &transport_interface, (void **)&service);
    if (SUCCEEDED(hr)) {
        Configuration *config = NULL;
        hr = service->methods->Activate(service, &config_interface, (void **)&config);
        if (SUCCEEDED(hr)) {
            hr = config->methods->Initialize(config, loop_transport, NULL, NULL);
            if (SUCCEEDED(hr)) {
                LPWSTR response = NULL;
                hr = config->methods->UpdateConfiguration(config, create_pair, &response);
                CoTaskMemFree(response);
                config->methods->Shutdown(config);
            }
            config->methods->unknown.Release((IUnknown *)config);
        }
        service->methods->unknown.Release((IUnknown *)service);
    }
    CoUninitialize();
    return FAILED(hr);
}
