package com.qcl.launcher.localization;

// Derived from the built-in assets by tools/qcl2zh/build.py.
final class Payload {
    private Payload() {}
    static String sha(String name) {
        switch(name) {
            case "bridge.jar": return "0d7210c17f8fe01bd85f22f4af39dbabe7864844a26af88a9126a21c7b84b0eb";
            case "book.tsv": return "e388a8b5559cbeca379a7eac1581961d607a44334c057ae62ef2f94e37ae26fa";
            case "glyphs.qf": return "7ce8e1f7b58f8910f7a9c9e2d8f4101a860b3b80fba5d594e293551b40d16f0e";
            case "arm64-v8a/libqcl2zh.so": return "3ea421baeff0ace43b135be43cccaafffd5490fdb1eddd6e072f57d90f294929";
            case "armeabi-v7a/libqcl2zh.so": return "0f9d4d9aee4bd7b6a71a144f2231991ed83e086f660fc7ffd8b8c337f55f6e7b";
            case "x86_64/libqcl2zh.so": return "254a20d57776a75ef7ceb86590a19fbd78932c2027578693b44b0ea5fd91f51a";
            case "x86/libqcl2zh.so": return "da71650576771eba7a054b0bd83da08f2b73945b8cb6346f83059347ba007533";
            default: throw new IllegalArgumentException("Unknown QCL2 language resource");
        }
    }
}
