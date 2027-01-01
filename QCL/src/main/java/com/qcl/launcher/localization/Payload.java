package com.qcl.launcher.localization;

// Derived from the built-in assets by tools/qcl2zh/build.py.
final class Payload {
    private Payload() {}
    static String sha(String name) {
        switch(name) {
            case "bridge-text.jar": return "04d4bff005002d40a509b8206d75c9d3b3e980cd7313bec420f1d5cfdd34fad5";
            case "bridge-saves.jar": return "a0bd72ea8e3edf6a3bb07acd100aaf463f9d47020e8902e44ca70f7038ca5644";
            case "bridge-audio.jar": return "34eab67d39e90c8a1b06f82915798a600193550c6b4244e086db3a41b69d3361";
            case "bridge-motion.jar": return "7d28cded0606053a97d38d79ff99a87bc80f04c087ce17f2bd56b42f533d9f53";
            case "arm64-v8a/libqcl2zh.so": return "9ddd8a72d6c4bd03b09af82b3a48a268565d537e3bf3e7c03bf447dafe89330f";
            case "armeabi-v7a/libqcl2zh.so": return "287cd1ad852011a0d6ca867e6b542726160cd5186fcfba08562f8eab274c7b4a";
            case "x86_64/libqcl2zh.so": return "99843521495d609a6d65d7cf9da2944f6d1e52693d4e08f0c32a373f3a5cf05e";
            case "x86/libqcl2zh.so": return "554bdcb1544c1d491fb6fb55d9f3ce3057e2b2504433af5cbfef37321b47fc30";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
