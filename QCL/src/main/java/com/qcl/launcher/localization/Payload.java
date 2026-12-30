package com.qcl.launcher.localization;

// Derived from the built-in assets by tools/qcl2zh/build.py.
final class Payload {
    private Payload() {}
    static String sha(String name) {
        switch(name) {
            case "bridge.jar": return "08f243b564116209ab9b90e1f1140a827464ab7df56a2ac0f5cda0b31af58dff";
            case "arm64-v8a/libqcl2zh.so": return "04f3030be1a2c70ec90811ff950259f4b1b0676031687b057e697eeea87ce9ec";
            case "armeabi-v7a/libqcl2zh.so": return "6ddcb5de362ed57e5c0a4b4a795abf7037624c7fd494db4cd67ae6baf88eb4de";
            case "x86_64/libqcl2zh.so": return "6071097f0f18f287b39061da11848b2f68bff4cee4e2b86596d69d149e9234ef";
            case "x86/libqcl2zh.so": return "6cb9fd990bffa34926049704d5048dbe5ba79a30c4b095523d62d42d41fa49d6";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
