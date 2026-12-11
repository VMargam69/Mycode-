#include <jni.h>
#include <sstream>
#include <string>
#include "patchforge_engine.hpp"

namespace {

std::u16string jstringToU16(JNIEnv* env, jstring jstr) {
    if (jstr == nullptr) return u"";
    const jsize len = env->GetStringLength(jstr);
    const jchar* chars = env->GetStringChars(jstr, nullptr);
    std::u16string result(reinterpret_cast<const char16_t*>(chars), static_cast<size_t>(len));
    env->ReleaseStringChars(jstr, chars);
    return result;
}

jstring u16ToJstring(JNIEnv* env, const std::u16string& str) {
    return env->NewString(
        reinterpret_cast<const jchar*>(str.data()),
        static_cast<jsize>(str.size())
    );
}

void appendAscii(std::u16string& out, const std::string& ascii) {
    for (char c : ascii) {
        out.push_back(static_cast<char16_t>(static_cast<unsigned char>(c)));
    }
}

void appendJsonString(std::u16string& out, const std::u16string& value) {
    out.push_back(u'"');
    for (char16_t c : value) {
        switch (c) {
            case u'"':  appendAscii(out, "\\\""); break;
            case u'\\': appendAscii(out, "\\\\"); break;
            case u'\n': appendAscii(out, "\\n");  break;
            case u'\r': appendAscii(out, "\\r");  break;
            case u'\t': appendAscii(out, "\\t");  break;
            default:
                if (c < 0x20) {
                    char buf[8];
                    std::snprintf(buf, sizeof(buf), "\\u%04x", static_cast<unsigned int>(c));
                    appendAscii(out, buf);
                } else {
                    out.push_back(c);
                }
                break;
        }
    }
    out.push_back(u'"');
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeNormalizeText(
    JNIEnv* env,
    jobject /* thiz */,
    jstring input
) {
    const auto u16 = jstringToU16(env, input);
    return u16ToJstring(env, patchforge::normalizeText(u16));
}

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeFindOccurrences(
    JNIEnv* env,
    jobject /* thiz */,
    jstring content,
    jstring findBlock,
    jboolean flexibleIndent
) {
    const auto occs = patchforge::findOccurrences(
        jstringToU16(env, content),
        jstringToU16(env, findBlock),
        flexibleIndent == JNI_TRUE
    );

    std::u16string json;
    json.push_back(u'[');
    for (size_t i = 0; i < occs.size(); ++i) {
        if (i > 0) json.push_back(u',');
        const auto& o = occs[i];
        std::ostringstream oss;
        oss << "{\"s\":" << o.startOffset
            << ",\"l\":" << o.length
            << ",\"sl\":" << o.startLine
            << ",\"el\":" << o.endLine
            << ",\"f\":" << (o.isFlexible ? "true" : "false")
            << "}";
        appendAscii(json, oss.str());
    }
    json.push_back(u']');
    return u16ToJstring(env, json);
}

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeFindFuzzyCandidates(
    JNIEnv* env,
    jobject /* thiz */,
    jstring content,
    jstring findBlock,
    jdouble minSimilarity,
    jint maxResults
) {
    const auto cands = patchforge::findFuzzyCandidates(
        jstringToU16(env, content),
        jstringToU16(env, findBlock),
        static_cast<double>(minSimilarity),
        static_cast<int32_t>(maxResults)
    );

    std::u16string json;
    json.push_back(u'[');
    for (size_t i = 0; i < cands.size(); ++i) {
        if (i > 0) json.push_back(u',');
        const auto& c = cands[i];
        std::ostringstream oss;
        oss << "{\"sl\":" << c.startLine
            << ",\"el\":" << c.endLine
            << ",\"s\":" << c.startOffset
            << ",\"l\":" << c.length
            << ",\"p\":" << c.similarityPercent
            << "}";
        appendAscii(json, oss.str());
    }
    json.push_back(u']');
    return u16ToJstring(env, json);
}

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeComputeLineDiff(
    JNIEnv* env,
    jobject /* thiz */,
    jstring fileLine,
    jstring findLine
) {
    const auto diff = patchforge::computeLineDiff(
        jstringToU16(env, fileLine),
        jstringToU16(env, findLine)
    );

    std::u16string json;
    std::ostringstream head;
    head << "{\"col\":" << diff.firstDiffColumn
         << ",\"lead\":" << diff.leadingWhitespaceDelta
         << ",\"trail\":" << (diff.trailingWhitespaceDiff ? "true" : "false")
         << ",\"ws\":" << (diff.internalWhitespaceOnly ? "true" : "false")
         << ",\"case\":" << (diff.caseOnlyDiff ? "true" : "false")
         << ",\"ghost\":" << (diff.hasGhostChars ? "true" : "false")
         << ",\"segs\":[";
    appendAscii(json, head.str());

    for (size_t i = 0; i < diff.segments.size(); ++i) {
        if (i > 0) json.push_back(u',');
        const auto& seg = diff.segments[i];
        std::ostringstream opStr;
        opStr << "{\"o\":" << static_cast<int32_t>(seg.op) << ",\"t\":";
        appendAscii(json, opStr.str());
        appendJsonString(json, seg.text);
        json.push_back(u'}');
    }
    appendAscii(json, "]}");
    return u16ToJstring(env, json);
}

JNIEXPORT jboolean JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeIsBracketBalanced(
    JNIEnv* env,
    jobject /* thiz */,
    jstring text
) {
    return patchforge::isBracketBalanced(jstringToU16(env, text)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeAutoFixFindBlock(
    JNIEnv* env,
    jobject /* thiz */,
    jstring content,
    jint startLine1Based,
    jint endLine1Based
) {
    const auto res = patchforge::autoFixFindBlock(
        jstringToU16(env, content),
        static_cast<int32_t>(startLine1Based),
        static_cast<int32_t>(endLine1Based)
    );

    std::u16string json;
    std::ostringstream head;
    head << "{\"sl\":" << res.healedStartLine
         << ",\"el\":" << res.healedEndLine
         << ",\"bh\":" << (res.wasBracketHealed ? "true" : "false")
         << ",\"ce\":" << res.contextLinesExpanded
         << ",\"mc\":" << res.resultingMatchCount
         << ",\"b\":";
    appendAscii(json, head.str());
    appendJsonString(json, res.fixedFindBlock);
    json.push_back(u'}');
    return u16ToJstring(env, json);
}

JNIEXPORT jstring JNICALL
Java_com_example_patchforge_engine_NativePatchEngine_nativeApplyProportionalIndent(
    JNIEnv* env,
    jobject /* thiz */,
    jstring matchedFileBlock,
    jstring originalFindBlock,
    jstring replaceBlock
) {
    const auto res = patchforge::applyProportionalIndent(
        jstringToU16(env, matchedFileBlock),
        jstringToU16(env, originalFindBlock),
        jstringToU16(env, replaceBlock)
    );
    return u16ToJstring(env, res);
}

} // extern "C"
