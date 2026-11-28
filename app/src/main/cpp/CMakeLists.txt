cmake_minimum_required(VERSION 3.22.1)
project(pdfium_ext C)
add_library(pdfium_ext SHARED pdfium_ext.c)
target_link_libraries(pdfium_ext dl)
