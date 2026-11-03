cmake_minimum_required(VERSION 3.10)
project(FurnexaMpiEngine)

set(CMAKE_CXX_STANDARD 17)

# MS-MPI paths on Windows
include_directories("C:/Program Files (x86)/Microsoft SDKs/MPI/Include")
link_directories("C:/Program Files (x86)/Microsoft SDKs/MPI/Lib/x64")

add_executable(furnexa_mpi main.cpp)

# Link against MS-MPI library (msmpi.lib)
target_link_libraries(furnexa_mpi mpi)
