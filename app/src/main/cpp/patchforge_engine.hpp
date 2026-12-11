#ifndef PATCHFORGE_ENGINE_HPP
#define PATCHFORGE_ENGINE_HPP

#include <cstdint>
#include <string>
#include <vector>

namespace patchforge {

struct Occurrence {
    int32_t startOffset;
    int32_t length;
    int32_t startLine; // 1-based
    int32_t endLine;   // 1-based
    bool isFlexible;
};

struct FuzzyCandidate {
    int32_t startLine; // 1-based
    int32_t endLine;   // 1-based
    int32_t startOffset;
    int32_t length;
    int32_t similarityPercent; // 0..100
};

enum class DiffOp : int32_t {
    EQ = 0,
    DEL = 1,
    INS = 2
};

struct DiffSegment {
    DiffOp op;
    std::u16string text;
};

struct LineDiffResult {
    std::vector<DiffSegment> segments;
    int32_t firstDiffColumn; // 0-based, -1 if identical
    int32_t leadingWhitespaceDelta; // fileLeading - findLeading
    bool trailingWhitespaceDiff;
    bool internalWhitespaceOnly;
    bool caseOnlyDiff;
    bool hasGhostChars;
};

struct AutoFixResult {
    std::u16string fixedFindBlock;
    int32_t healedStartLine; // 1-based
    int32_t healedEndLine;   // 1-based
    bool wasBracketHealed;
    int32_t contextLinesExpanded;
    int32_t resultingMatchCount;
};

// Normalize CRLF -> LF, NBSP -> space, strip ZWSP & BOM, strictly preserve ZWJ (U+200D) & ZWNJ (U+200C)
std::u16string normalizeText(const std::u16string& input);

// Exact substring match first; if flexibleIndent == true and exact returns 0, line-by-line trimmed match
std::vector<Occurrence> findOccurrences(
    const std::u16string& content,
    const std::u16string& findBlock,
    bool flexibleIndent
);

// Anchor-based weighted bigram fuzzy block locator; returns top distinct candidates >= minSimilarity
std::vector<FuzzyCandidate> findFuzzyCandidates(
    const std::u16string& content,
    const std::u16string& findBlock,
    double minSimilarity = 0.65,
    int32_t maxResults = 3
);

// Character-level LCS diff + whitespace/case/ghost-char diagnostics
LineDiffResult computeLineDiff(
    const std::u16string& fileLine,
    const std::u16string& findLine
);

// Check bracket balance {}, (), []
bool isBracketBalanced(const std::u16string& text);

// Heal clipped brackets (+-3 lines) and expand context (up to 4 lines each side) until unique match
AutoFixResult autoFixFindBlock(
    const std::u16string& content,
    int32_t startLine1Based,
    int32_t endLine1Based
);

// Shift Replace block leading indentation proportionally to match actual file indentation
std::u16string applyProportionalIndent(
    const std::u16string& matchedFileBlock,
    const std::u16string& originalFindBlock,
    const std::u16string& replaceBlock
);

} // namespace patchforge

#endif // PATCHFORGE_ENGINE_HPP
