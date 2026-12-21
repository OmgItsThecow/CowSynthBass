cmake_minimum_required(VERSION 3.22.1)
project("cowbass")

find_package(oboe REQUIRED CONFIG)

add_library(cowbass SHARED
    SynthEngine.cpp
    jni_bridge.cpp
)

target_include_directories(cowbass PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

target_link_libraries(cowbass
    oboe::oboe
    log
    android
)
