# LunarTune (2026)
# © cognitiveshadows03 — github.com/cognitiveshadows03
# GPL-3.0 License | Contributors: see git history
#
# Builds the JamesDSP engine (GPL-3.0, © James Fung —
# github.com/james34602/JamesDSPManager) together with LunarTune's thin host
# into one library the JamesDspAudioProcessor talks to.
cmake_minimum_required(VERSION 3.22.1)
project(lunartune_dsp LANGUAGES C)

file(GLOB_RECURSE JDSP_SOURCES CONFIGURE_DEPENDS
        ${CMAKE_CURRENT_SOURCE_DIR}/jamesdsp/*.c)

# The top-level cpthread.c is a pthread shim for ancient NDKs and defines the
# same symbols as the one inside eel2, which is the copy the upstream build
# compiles. Compiling both would duplicate them, so the top-level copy stays
# on disk for the header's sake but out of the library.
list(REMOVE_ITEM JDSP_SOURCES
        ${CMAKE_CURRENT_SOURCE_DIR}/jamesdsp/cpthread.c)

add_library(lunartune_dsp SHARED
        lunartune_dsp.c
        ${JDSP_SOURCES})

target_include_directories(lunartune_dsp PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR})

target_compile_options(lunartune_dsp PRIVATE
        -O2
        -std=gnu11
        -ffunction-sections
        -fdata-sections
        -DNDEBUG
        -w
        # This is vendored legacy C. A few diagnostics that used to be
        # warnings are errors in the newer compilers the NDK now ships; they
        # are downgraded back to warnings here, and -w above silences them.
        -Wno-error=incompatible-function-pointer-types
        -Wno-error=incompatible-pointer-types
        -Wno-error=implicit-function-declaration
        -Wno-error=implicit-int
        -Wno-error=int-conversion
        -Wno-error=return-mismatch
        -Wno-error=deprecated-non-prototype)

target_link_libraries(lunartune_dsp
        log
        m)
