package com.qcl.launcher.localization;

// Derived from the built-in assets by tools/qcl2zh/build.py.
final class Payload {
    private Payload() {}
    static String sha(String name) {
        switch(name) {
            case "bridge.jar": return "993fa0a1beccd4d487e67a7a61b15636db62011cf1416cfa59019eed94c6ed2c";
            case "arm64-v8a/libqcl2zh.so": return "52ef94f5de3ad2f07bdec4d2dd7afd4d15f6a5a0e87f5dc2b1ca3f10478408d7";
            case "armeabi-v7a/libqcl2zh.so": return "9fea3d08888eeccd2c29a10d7cab8808d57e009cbe4d570c3e24e697ff0c90fb";
            case "x86_64/libqcl2zh.so": return "34f296b36de2aecdc82f90aabbe4f8095a8ed273d75e0b653712758431979cc3";
            case "x86/libqcl2zh.so": return "14d7b597b042c28751307c51f9a2c2177b44073c9dff50527ef8bd34397d8421";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
