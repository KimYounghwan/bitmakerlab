cmake_minimum_required(VERSION 3.22.1)
project(beatlab_engine LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)

add_library(beatlab_engine SHARED
        Synth.cpp
        Renderer.cpp
        AudioEngine.cpp
        jni_bridge.cpp)

target_compile_features(beatlab_engine PRIVATE cxx_std_17)
target_compile_options(beatlab_engine PRIVATE -Wall -Wextra -Wno-unused-parameter -ffast-math)
target_link_libraries(beatlab_engine oboe::oboe log android)
