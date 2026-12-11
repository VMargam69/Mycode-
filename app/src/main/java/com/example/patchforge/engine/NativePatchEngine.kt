package com.example.patchforge.engine

import org.json.JSONArray
import org.json.JSONObject

/**
 * JNI bridge to the C++17 native engine (`libpatchforge_engine.so`).
 * Safely reports availability so pure JVM unit tests can transparently use [JvmPatchEngine].
 */
object NativePatchEngine {

    val isAvailable: Boolean = try {
        System.loadLibrary("patchforge_engine")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    private external fun nativeNormalizeText(input: String): String
    private external fun nativeFindOccurrences(
        content: String,
        findBlock: String,
        flexibleIndent: Boolean
    ): String

    private external fun nativeFindOccurrencesUtf8(
        contentUtf8: ByteArray,
        findBlockUtf8: ByteArray,
        flexibleIndent: Boolean
    ): String

    private external fun nativeFindFuzzyCandidates(
        content: String,
        findBlock: String,
        minSimilarity: Double,
        maxResults: Int
    ): String

    private external fun nativeFindFuzzyCandidatesUtf8(
        contentUtf8: ByteArray,
        findBlockUtf8: ByteArray,
        minSimilarity: Double,
        maxResults: Int
    ): String

    private external fun nativeComputeLineDiff(fileLine: String, findLine: String): String
    private external fun nativeIsBracketBalanced(text: String): Boolean
    private external fun nativeAutoFixFindBlock(
        content: String,
        startLine1Based: Int,
        endLine1Based: Int
    ): String

    private external fun nativeApplyProportionalIndent(
        matchedFileBlock: String,
        originalFindBlock: String,
        replaceBlock: String
    ): String

    fun normalizeText(input: String): String = nativeNormalizeText(input)

    fun findOccurrences(
        content: String,
        findBlock: String,
        flexibleIndent: Boolean
    ): List<MatchOccurrence> {
        val raw = if (content.length >= 16_384) {
            nativeFindOccurrencesUtf8(
                content.toByteArray(Charsets.UTF_8),
                findBlock.toByteArray(Charsets.UTF_8),
                flexibleIndent
            )
        } else {
            nativeFindOccurrences(content, findBlock, flexibleIndent)
        }
        val arr = JSONArray(raw)
        val out = ArrayList<MatchOccurrence>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            out.add(
                MatchOccurrence(
                    startOffset = obj.getInt("s"),
                    length = obj.getInt("l"),
                    startLine = obj.getInt("sl"),
                    endLine = obj.getInt("el"),
                    isFlexible = obj.getBoolean("f")
                )
            )
        }
        return out
    }

    fun findFuzzyCandidates(
        content: String,
        findBlock: String,
        minSimilarity: Double = 0.65,
        maxResults: Int = 3
    ): List<FuzzyCandidate> {
        val raw = if (content.length >= 16_384) {
            nativeFindFuzzyCandidatesUtf8(
                content.toByteArray(Charsets.UTF_8),
                findBlock.toByteArray(Charsets.UTF_8),
                minSimilarity,
                maxResults
            )
        } else {
            nativeFindFuzzyCandidates(content, findBlock, minSimilarity, maxResults)
        }
        val arr = JSONArray(raw)
        val out = ArrayList<FuzzyCandidate>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            out.add(
                FuzzyCandidate(
                    startLine = obj.getInt("sl"),
                    endLine = obj.getInt("el"),
                    startOffset = obj.getInt("s"),
                    length = obj.getInt("l"),
                    similarityPercent = obj.getInt("p")
                )
            )
        }
        return out
    }

    fun computeLineDiff(fileLine: String, findLine: String): LineDiffResult {
        val raw = nativeComputeLineDiff(fileLine, findLine)
        val obj = JSONObject(raw)
        val segsArr = obj.getJSONArray("segs")
        val segments = ArrayList<DiffSegment>(segsArr.length())
        for (i in 0 until segsArr.length()) {
            val s = segsArr.getJSONObject(i)
            val op = when (s.getInt("o")) {
                1 -> DiffOp.DEL
                2 -> DiffOp.INS
                else -> DiffOp.EQ
            }
            segments.add(DiffSegment(op = op, text = s.getString("t")))
        }
        return LineDiffResult(
            segments = segments,
            firstDiffColumn = obj.getInt("col"),
            leadingWhitespaceDelta = obj.getInt("lead"),
            trailingWhitespaceDiff = obj.getBoolean("trail"),
            internalWhitespaceOnly = obj.getBoolean("ws"),
            caseOnlyDiff = obj.getBoolean("case"),
            hasGhostChars = obj.getBoolean("ghost")
        )
    }

    fun isBracketBalanced(text: String): Boolean = nativeIsBracketBalanced(text)

    fun autoFixFindBlock(
        content: String,
        startLine1Based: Int,
        endLine1Based: Int
    ): AutoFixResult {
        val raw = nativeAutoFixFindBlock(content, startLine1Based, endLine1Based)
        val obj = JSONObject(raw)
        return AutoFixResult(
            fixedFindBlock = obj.getString("b"),
            healedStartLine = obj.getInt("sl"),
            healedEndLine = obj.getInt("el"),
            wasBracketHealed = obj.getBoolean("bh"),
            contextLinesExpanded = obj.getInt("ce"),
            resultingMatchCount = obj.getInt("mc")
        )
    }

    fun applyProportionalIndent(
        matchedFileBlock: String,
        originalFindBlock: String,
        replaceBlock: String
    ): String = nativeApplyProportionalIndent(matchedFileBlock, originalFindBlock, replaceBlock)
}
