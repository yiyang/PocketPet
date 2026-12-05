cmake_minimum_required(VERSION 3.22)

project("ai-chat" VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED true)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED true)

set(CMAKE_C_FLAGS   "${CMAKE_C_FLAGS}"   CACHE STRING "" FORCE)
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS}" CACHE STRING "" FORCE)

# --------------------------------------------------------------------------
# llama.cpp — declared dependency (like `pip install`, pinned to a version).
# Not vendored: CMake fetches the source at configure time and verifies SHA256.
# Pinned to v1.1.1 (commit 1579b02), whose C API matches ai_chat.cpp.
# --------------------------------------------------------------------------
include(FetchContent)
# Optional: point POCKETPET_LLAMA_SRC to a local extracted copy to build fully offline.
if(DEFINED ENV{POCKETPET_LLAMA_SRC})
    set(FETCHCONTENT_SOURCE_DIR_LLAMA_CPP "$ENV{POCKETPET_LLAMA_SRC}")
endif()
FetchContent_Declare(
        llama_cpp
        URL      https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/v1.1.1
        URL_HASH SHA256=fc070bab744397dba8bff7caf1b14346ff6305418da6a456ac5b74e293e4ed7b
        DOWNLOAD_EXTRACT_TIMESTAMP TRUE
)

# --------------------------------------------------------------------------
# AI Chat library — platform flags (read by llama.cpp / ggml at configure time)
# --------------------------------------------------------------------------

if(DEFINED ANDROID_ABI)
    message(STATUS "Detected Android ABI: ${ANDROID_ABI}")
    if(ANDROID_ABI STREQUAL "arm64-v8a")
        set(GGML_SYSTEM_ARCH "ARM")
        # KleidiAI needs a prebuilt lib from GitHub; disabled for offline builds.
        # Pure CPU backend still works (arm64 native).
        set(GGML_CPU_KLEIDIAI OFF)
        set(GGML_OPENMP ON)
    elseif(ANDROID_ABI STREQUAL "x86_64")
        set(GGML_SYSTEM_ARCH "x86")
        set(GGML_CPU_KLEIDIAI OFF)
        set(GGML_OPENMP OFF)
    else()
        message(FATAL_ERROR "Unsupported ABI: ${ANDROID_ABI}")
    endif()
endif()

# Pull in llama.cpp source + targets (llama, llama-common, ggml, ...)
FetchContent_MakeAvailable(llama_cpp)
set(LLAMA_SRC ${llama_cpp_SOURCE_DIR})

add_library(${CMAKE_PROJECT_NAME} SHARED
        ai_chat.cpp)

target_compile_definitions(${CMAKE_PROJECT_NAME} PRIVATE
        GGML_SYSTEM_ARCH=${GGML_SYSTEM_ARCH}
        GGML_CPU_KLEIDIAI=$<BOOL:${GGML_CPU_KLEIDIAI}>
        GGML_OPENMP=$<BOOL:${GGML_OPENMP}>
)

target_include_directories(${CMAKE_PROJECT_NAME} PRIVATE
        ${LLAMA_SRC}
        ${LLAMA_SRC}/common
        ${LLAMA_SRC}/include
        ${LLAMA_SRC}/ggml/include
        ${LLAMA_SRC}/ggml/src)

target_link_libraries(${CMAKE_PROJECT_NAME}
        llama
        llama-common
        android
        log)
