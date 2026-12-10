cmake_minimum_required(VERSION 3.16)
project(nomiturbo_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

option(NOMITURBO_BUILD_TESTS "Build standalone C++ unit tests" ON)
option(NOMITURBO_BUILD_JNI "Build JNI shared library" ON)

add_library(nomiturbo_core STATIC
    src/nomiturbo_index.cpp
)
target_include_directories(nomiturbo_core PUBLIC include)
set_target_properties(nomiturbo_core PROPERTIES POSITION_INDEPENDENT_CODE ON)

if (MSVC)
    target_compile_options(nomiturbo_core PRIVATE /O2 /W4)
else()
    target_compile_options(nomiturbo_core PRIVATE -O3 -Wall -Wextra -fvisibility=hidden)
endif()

if (NOMITURBO_BUILD_JNI)
    find_package(JNI REQUIRED)
    add_library(nomiturbo_native SHARED
        src/jni_bridge.cpp
    )
    target_link_libraries(nomiturbo_native PRIVATE nomiturbo_core)
    target_include_directories(nomiturbo_native PRIVATE ${JNI_INCLUDE_DIRS})

    if (MSVC)
        target_compile_options(nomiturbo_native PRIVATE /O2 /W4)
    else()
        target_compile_options(nomiturbo_native PRIVATE -O3 -Wall -Wextra -fvisibility=hidden)
        if (ANDROID)
            target_link_options(nomiturbo_native PRIVATE -static-libstdc++)
        elseif (UNIX AND NOT APPLE)
            target_link_options(nomiturbo_native PRIVATE -static-libstdc++ -static-libgcc)
        endif()
    endif()
endif()

if (NOMITURBO_BUILD_TESTS)
    enable_testing()
    add_executable(test_index tests/test_index.cpp)
    target_link_libraries(test_index PRIVATE nomiturbo_core)
    add_test(NAME index_roundtrip COMMAND test_index)
endif()
