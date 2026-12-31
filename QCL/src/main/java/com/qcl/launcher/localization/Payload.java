package com.qcl.launcher.localization;

// Derived from the built-in assets by tools/qcl2zh/build.py.
final class Payload {
    private Payload() {}
    static String sha(String name) {
        switch(name) {
            case "bridge.jar": return "7392aaa318c5dec8e91d3141e6a111aeffcf81c8cc8246316fb186479d3931a0";
            case "arm64-v8a/libqcl2zh.so": return "3ea421baeff0ace43b135be43cccaafffd5490fdb1eddd6e072f57d90f294929";
            case "armeabi-v7a/libqcl2zh.so": return "0f9d4d9aee4bd7b6a71a144f2231991ed83e086f660fc7ffd8b8c337f55f6e7b";
            case "x86_64/libqcl2zh.so": return "254a20d57776a75ef7ceb86590a19fbd78932c2027578693b44b0ea5fd91f51a";
            case "x86/libqcl2zh.so": return "da71650576771eba7a054b0bd83da08f2b73945b8cb6346f83059347ba007533";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
