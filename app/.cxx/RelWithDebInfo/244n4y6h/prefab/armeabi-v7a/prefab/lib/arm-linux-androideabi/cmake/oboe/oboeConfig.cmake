if(NOT TARGET oboe::oboe)
add_library(oboe::oboe SHARED IMPORTED)
set_target_properties(oboe::oboe PROPERTIES
    IMPORTED_LOCATION "/home/runner/.gradle/caches/8.14.3/transforms/f25a23cf4d21c251bbc7bfbd074c62bc/transformed/oboe-1.9.0/prefab/modules/oboe/libs/android.armeabi-v7a/liboboe.so"
    INTERFACE_INCLUDE_DIRECTORIES "/home/runner/.gradle/caches/8.14.3/transforms/f25a23cf4d21c251bbc7bfbd074c62bc/transformed/oboe-1.9.0/prefab/modules/oboe/include"
    INTERFACE_LINK_LIBRARIES ""
)
endif()

