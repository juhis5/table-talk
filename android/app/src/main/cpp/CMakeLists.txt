# Builds libtabletalk, the app's one native library: the JNI adapters with libopus linked in.
# AGP runs this for the device ABIs; the buildHostNative task runs it for the JVM unit tests.
cmake_minimum_required(VERSION 4.1)
project(tabletalk LANGUAGES C CXX)

if(NOT OPUS_SOURCE_DIR)
    message(FATAL_ERROR "Pass -DOPUS_SOURCE_DIR=<unpacked libopus source>")
endif()

# Only the codec itself: no tests, tools, neural extensions or install metadata.
set(BUILD_TESTING OFF)
set(OPUS_BUILD_TESTING OFF)
set(OPUS_BUILD_PROGRAMS OFF)
set(OPUS_DRED OFF)
set(OPUS_OSCE OFF)
set(OPUS_INSTALL_PKG_CONFIG_MODULE OFF)
set(OPUS_INSTALL_CMAKE_CONFIG_MODULE OFF)
# The static libopus goes into a shared library.
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
add_subdirectory("${OPUS_SOURCE_DIR}" opus EXCLUDE_FROM_ALL)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
add_library(tabletalk SHARED opus_jni.cpp ring_jni.cpp)
target_link_libraries(tabletalk PRIVATE Opus::opus)
if(ANDROID)
    # The audio streams exist only on a phone. Oboe comes from its AAR, through prefab.
    find_package(oboe REQUIRED CONFIG)
    target_sources(tabletalk PRIVATE voice_stream.cpp voice_stream_jni.cpp)
    target_link_libraries(tabletalk PRIVATE oboe::oboe aaudio)
else()
    # What the JVM tests need and the app must not ship.
    target_sources(tabletalk PRIVATE ring_callback_host_jni.cpp)
endif()
target_compile_options(tabletalk PRIVATE -Wall -Wextra -Werror)

# Unoptimised Opus is too slow for real time, so debug builds optimise too. These come after the
# build type's flags on the command line, so they win over -O0.
target_compile_options(opus PRIVATE -O2)
target_compile_options(tabletalk PRIVATE -O2)

# The NDK brings its own jni.h; a host build takes it from the JDK.
if(NOT ANDROID)
    string(TOLOWER "${CMAKE_SYSTEM_NAME}" jni_platform)
    target_include_directories(tabletalk PRIVATE "${JAVA_HOME}/include" "${JAVA_HOME}/include/${jni_platform}")
endif()
