cmake_minimum_required(VERSION 3.22.1)
project(fosforo_rslc C)
set(RSLC_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../third_party/rslc")
add_library(fosforo_rslc SHARED
    rslc_jni.c
    ${RSLC_ROOT}/gfx/shaders/rslc_front.c
    ${RSLC_ROOT}/gfx/shaders/rslc_ir.c
    ${RSLC_ROOT}/gfx/shaders/rslc_emit.c)
target_include_directories(fosforo_rslc PRIVATE ${RSLC_ROOT}/include ${RSLC_ROOT}/gfx/shaders)
target_compile_definitions(fosforo_rslc PRIVATE RSLC_NO_DXBC)
target_compile_options(fosforo_rslc PRIVATE -fvisibility=hidden)
target_link_libraries(fosforo_rslc PRIVATE m)
