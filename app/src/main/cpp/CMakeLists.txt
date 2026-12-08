cmake_minimum_required(VERSION 3.22.1)
project(droidramlab_native C CXX)

add_library(
        droidramlab_native
        SHARED
        native_runtime.cpp
        ext4_reader.cpp)

find_library(log-lib log)

target_link_libraries(
        droidramlab_native
        ${log-lib})

target_compile_options(droidramlab_native PRIVATE -Wall -Wextra -fno-exceptions)
