cmake_minimum_required(VERSION 3.22.1)

project("patchforge_engine" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(
    patchforge_engine
    SHARED
    patchforge_engine.cpp
    patchforge_jni.cpp
)

target_compile_options(
    patchforge_engine
    PRIVATE
    -O3
    -Wall
    -Wextra
    -fno-rtti
)

# Android 15+/16 16 KB ELF page alignment compliance
target_link_options(
    patchforge_engine
    PRIVATE
    "-Wl,-z,max-page-size=16384"
)

find_library(log-lib log)

target_link_libraries(
    patchforge_engine
    PRIVATE
    ${log-lib}
)
