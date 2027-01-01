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
            case "arm64-v8a/libqcl2zh.so": return "3200e90cb2f5152c6c809168f0d4bd0c134538ca4c6f802225516d424e52c617";
            case "armeabi-v7a/libqcl2zh.so": return "517665804067a6e8751d31fbd032a451c493b8675107bfc67307103ff0b30ed0";
            case "x86_64/libqcl2zh.so": return "7c2dd578b568a4e568e4ba921bac319f2610dbf5abbd8b1108661c67ef98c967";
            case "x86/libqcl2zh.so": return "0618f720b9bc3f739f7a5b6b6784246b0addfbd3b79dfd95095b7782a9c0f477";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
