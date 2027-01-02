package com.qcl.launcher.launcher.starling;


import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static com.qcl.launcher.launcher.starling.StarlingCatalog.*;

/**
 * Trust is per package, not per feed, filename or website. These are public signing certificate
 * fingerprints extracted from the full releases below, never login keys. A new signer needs review.
 * The fallback entries contain URLs and hashes only; QCL ships no Starling binaries or game data.
 */
final class StarlingTrust {
    static final int MIN_SDK = 26;
    static final String ACTIVITY_PREFIX = "io.github.juanluci.starling.";
    private static final String LOCALIZED_CERT = "04fa37b8b9133d0e85e3bfe4304b177bb9ba74e41513adb22dcf22af7d9ebc46";
    private static final String ORIGINAL_CERT = "8e70616068ea5ba262b276f7cb256b431eaca03a957bbefcd6fb1ae11b0638fe";

    static String packageName(Source s) {
        switch (s) {
            case CHINESE: return "io.github.juanluci.horizonn";
            case TEST: return "io.github.juanluci.horizonn.beta";
            case UPSTREAM: return "io.github.juanluci.starling";
            default: throw new AssertionError();
        }
    }

    static boolean accepts(Source source, String packageName, String fingerprint) {
        return packageName(source).equals(packageName)
                && (source == Source.UPSTREAM ? ORIGINAL_CERT : LOCALIZED_CERT).equals(fingerprint);
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            result.append(Character.forDigit((b >> 4) & 15, 16));
            result.append(Character.forDigit(b & 15, 16));
        }
        return result.toString();
    }

    static Release bundled(Source s, String abi) {
        if (abi == null || !abi.equals(s.abi(new String[]{abi}))) throw new IllegalArgumentException("ABI");
        if (s == Source.CHINESE) {
            String tag = "v0.9.0-zh-cn.21", file = "starling-0.9.0-arm64-v8a-zh-cn-built-r38.apk";
            Set<String> links = new LinkedHashSet<>();
            links.add(MIRROR + file);
            links.add(s.github(tag, file));
            return new Release(s, Origin.BUNDLED, tag, abi, 21, "", new Artifact(
                    "3f750e3301c233b0ceeba6c29afaea783161d101e343d801244ce69cbb1389ad",
                    116316629, "", links), null);
        }
        if (s == Source.TEST) {
            String tag = "v0.9.3-zh-cn.22-beta.9";
            String file = "starling-beta-0.9.3-zh-cn.22-beta.9.apk";
            return new Release(s, Origin.BUNDLED, tag, abi, 66, "", new Artifact(
                    "2952bcf253b1e4885d0816006c6ad945afef921042844953e9297ccd1060c754",
                    139047264, "", Collections.singleton(s.github(tag, file))), null);
        }
        String tag = "v0.9.4";
        String file = "starling-0.9.4-" + abi + ".apk";
        long bytes;
        String hash;
        switch (abi) {
            case ARM64:
                bytes = 95218417;
                hash = "2bc0841f5cc6bba68a628d1676c8acf5dfcb728673b9b6c662c183cf49d45993";
                break;
            case "armeabi-v7a":
                bytes = 55879596;
                hash = "45362480a1d29294bece18e2eaf5533113503eb1a82145b9a61763668a10e0c6";
                break;
            case "x86":
                bytes = 72198028;
                hash = "808b67e91e7617bdce7e245081b79682ad6c41b97a460747ad4f616957c1ae30";
                break;
            case "x86_64":
                bytes = 66770840;
                hash = "d1028902b1d23037d7731d664007a70e2e0285c6f6256d9ae77339bc98de2f77";
                break;
            default: throw new IllegalArgumentException("ABI");
        }
        return new Release(s, Origin.BUNDLED, tag, abi, 0, "", new Artifact(
                hash, bytes, "", Collections.singleton(s.github(tag, file))), null);
    }

    static boolean acceptable(Release candidate, Release baseline) {
        // Do not silently substitute another APK for a version previously reviewed.
        if (compare(candidate, baseline) < 0) return false;
        return !candidate.tag.equals(baseline.tag)
                || candidate.full.sha256.equals(baseline.full.sha256);
    }

    private StarlingTrust() {}
}
