cmake_minimum_required(VERSION 3.22.1)
project(mexxzengine LANGUAGES CXX)

add_library(mexxzengine SHARED
    native_engine.cpp
    middle_bridge.cpp
    tiled_enhancer.cpp
    scene_cut.cpp
    frame_analyzer.cpp
    frame_interpolator.cpp
)

target_compile_features(mexxzengine PRIVATE cxx_std_20)

find_library(log-lib log)
find_library(jnigraphics-lib jnigraphics)

target_link_libraries(mexxzengine
    ${log-lib}
    ${jnigraphics-lib}
)
