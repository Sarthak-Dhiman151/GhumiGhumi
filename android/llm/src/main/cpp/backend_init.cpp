#include "backend_init.h"
#include "llama.h"
#include <mutex>

void ghumi_initialize_backend() {
    static std::once_flag once;
    std::call_once(once, llama_backend_init);
}
