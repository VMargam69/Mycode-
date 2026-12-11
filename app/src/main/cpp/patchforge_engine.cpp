#include "patchforge_engine.hpp"

#include <algorithm>
#include <cmath>
#include <unordered_map>
#include <unordered_set>

namespace patchforge {

namespace {

struct LineSpan {
    int32_t start;  // inclusive char16 offset
    int32_t end;    // exclusive char16 offset (excludes '\n')
    std::u16string text;
    std::u16string trimmed;
};

inline bool isHorizWs(char16_t c) {
    return c == u' ' || c == u'\t';
}

std::u16string trimHoriz(const std::u16string& s) {
    size_t start = 0;
    while (start < s.size() && isHorizWs(s[start])) {
        ++start;
    }
    size_t end = s.size();
    while (end > start && isHorizWs(s[end - 1])) {
        --end;
    }
    return s.substr(start, end - start);
}

std::vector<LineSpan> splitLines(const std::u16string& text) {
    std::vector<LineSpan> lines;
    const int32_t n = static_cast<int32_t>(text.size());
    int32_t start = 0;
    for (int32_t i = 0; i <= n; ++i) {
        if (i == n || text[static_cast<size_t>(i)] == u'\n') {
            std::u16string lineStr = text.substr(
                static_cast<size_t>(start),
                static_cast<size_t>(i - start)
            );
            lines.push_back(LineSpan{start, i, lineStr, trimHoriz(lineStr)});
            start = i + 1;
        }
    }
    return lines;
}

int32_t offsetToLine1Based(const std::u16string& text, int32_t offset) {
    int32_t line = 1;
    const int32_t limit = std::min(offset, static_cast<int32_t>(text.size()));
    for (int32_t i = 0; i < limit; ++i) {
        if (text[static_cast<size_t>(i)] == u'\n') {
            ++line;
        }
    }
    return line;
}

char16_t toAsciiLower(char16_t c) {
    if (c >= u'A' && c <= u'Z') {
        return static_cast<char16_t>(c + 32);
    }
    return c;
}

std::u16string collapseWs(const std::u16string& s) {
    std::u16string out;
    out.reserve(s.size());
    bool inWs = false;
    for (char16_t c : s) {
        if (isHorizWs(c)) {
            if (!inWs && !out.empty()) {
                out.push_back(u' ');
            }
            inWs = true;
        } else {
            out.push_back(c);
            inWs = false;
        }
    }
    if (!out.empty() && out.back() == u' ') {
        out.pop_back();
    }
    return out;
}

bool containsGhostChar(const std::u16string& s) {
    for (char16_t c : s) {
        if (c == 0x00A0 || c == 0x200B || c == 0xFEFF ||
            c == 0x201C || c == 0x201D || c == 0x2018 || c == 0x2019) {
            return true;
        }
    }
    return false;
}

// Dice bigram similarity on char16_t strings (0.0 .. 1.0)
double bigramSimilarity(const std::u16string& aRaw, const std::u16string& bRaw) {
    const std::u16string a = trimHoriz(aRaw);
    const std::u16string b = trimHoriz(bRaw);
    if (a.empty() && b.empty()) return 1.0;
    if (a.empty() || b.empty()) return 0.0;
    if (a == b) return 1.0;
    if (a.size() < 2 || b.size() < 2) {
        return (a.size() == 1 && b.size() == 1 && toAsciiLower(a[0]) == toAsciiLower(b[0])) ? 0.9 : 0.0;
    }

    std::unordered_map<uint32_t, int32_t> countsA;
    countsA.reserve(a.size());
    for (size_t i = 0; i + 1 < a.size(); ++i) {
        const uint32_t key = (static_cast<uint32_t>(toAsciiLower(a[i])) << 16) |
                             static_cast<uint32_t>(toAsciiLower(a[i + 1]));
        countsA[key]++;
    }

    int32_t intersection = 0;
    for (size_t i = 0; i + 1 < b.size(); ++i) {
        const uint32_t key = (static_cast<uint32_t>(toAsciiLower(b[i])) << 16) |
                             static_cast<uint32_t>(toAsciiLower(b[i + 1]));
        auto it = countsA.find(key);
        if (it != countsA.end() && it->second > 0) {
            ++intersection;
            it->second--;
        }
    }

    const double total = static_cast<double>((a.size() - 1) + (b.size() - 1));
    return (2.0 * static_cast<double>(intersection)) / total;
}

struct BracketState {
    int32_t curly = 0;
    int32_t paren = 0;
    int32_t square = 0;
    bool dippedNegative = false;
};

BracketState analyzeBrackets(const std::u16string& text) {
    BracketState state;
    bool inSingle = false;
    bool inDouble = false;
    bool inLineComment = false;
    bool inBlockComment = false;
    bool escaped = false;

    const size_t n = text.size();
    for (size_t i = 0; i < n; ++i) {
        const char16_t c = text[i];
        const char16_t next = (i + 1 < n) ? text[i + 1] : 0;

        if (inLineComment) {
            if (c == u'\n') inLineComment = false;
            continue;
        }
        if (inBlockComment) {
            if (c == u'*' && next == u'/') {
                inBlockComment = false;
                ++i;
            }
            continue;
        }
        if (inSingle) {
            if (escaped) {
                escaped = false;
            } else if (c == u'\\') {
                escaped = true;
            } else if (c == u'\'' || c == u'\n') {
                inSingle = false;
            }
            continue;
        }
        if (inDouble) {
            if (escaped) {
                escaped = false;
            } else if (c == u'\\') {
                escaped = true;
            } else if (c == u'"' || c == u'\n') {
                inDouble = false;
            }
            continue;
        }

        if (c == u'/' && next == u'/') {
            inLineComment = true;
            ++i;
            continue;
        }
        if (c == u'/' && next == u'*') {
            inBlockComment = true;
            ++i;
            continue;
        }
        if (c == u'\'') {
            inSingle = true;
            continue;
        }
        if (c == u'"') {
            inDouble = true;
            continue;
        }

        switch (c) {
            case u'{': state.curly++; break;
            case u'}':
                state.curly--;
                if (state.curly < 0) state.dippedNegative = true;
                break;
            case u'(': state.paren++; break;
            case u')':
                state.paren--;
                if (state.paren < 0) state.dippedNegative = true;
                break;
            case u'[': state.square++; break;
            case u']':
                state.square--;
                if (state.square < 0) state.dippedNegative = true;
                break;
            default: break;
        }
    }
    return state;
}

int32_t measureIndentColumns(const std::u16string& line) {
    int32_t cols = 0;
    for (char16_t c : line) {
        if (c == u' ') {
            cols += 1;
        } else if (c == u'\t') {
            cols += 4;
        } else {
            break;
        }
    }
    return cols;
}

bool usesTabsForIndent(const std::u16string& block) {
    int32_t tabLines = 0;
    int32_t spaceLines = 0;
    auto lines = splitLines(block);
    for (const auto& l : lines) {
        if (l.trimmed.empty()) continue;
        if (!l.text.empty() && l.text[0] == u'\t') tabLines++;
        else if (!l.text.empty() && l.text[0] == u' ') spaceLines++;
    }
    return tabLines > spaceLines;
}

std::u16string makeIndent(int32_t cols, bool preferTabs) {
    if (cols <= 0) return u"";
    if (preferTabs) {
        int32_t tabs = cols / 4;
        int32_t rem = cols % 4;
        return std::u16string(static_cast<size_t>(tabs), u'\t') +
               std::u16string(static_cast<size_t>(rem), u' ');
    }
    return std::u16string(static_cast<size_t>(cols), u' ');
}

int32_t firstNonEmptyIndentCols(const std::vector<LineSpan>& lines) {
    for (const auto& l : lines) {
        if (!l.trimmed.empty()) {
            return measureIndentColumns(l.text);
        }
    }
    return 0;
}

} // namespace

std::u16string normalizeText(const std::u16string& input) {
    std::u16string out;
    out.reserve(input.size());
    const size_t n = input.size();
    for (size_t i = 0; i < n; ++i) {
        const char16_t c = input[i];
        if (c == u'\r') {
            if (i + 1 < n && input[i + 1] == u'\n') {
                ++i;
            }
            out.push_back(u'\n');
        } else if (c == 0x00A0) {
            out.push_back(u' ');
        } else if (c == 0x200B || c == 0xFEFF) {
            // Strip ZWSP and BOM, while STRICTLY preserving ZWJ (0x200D) & ZWNJ (0x200C)
            continue;
        } else {
            out.push_back(c);
        }
    }
    return out;
}

std::vector<Occurrence> findOccurrences(
    const std::u16string& content,
    const std::u16string& findBlock,
    bool flexibleIndent
) {
    std::vector<Occurrence> results;
    if (findBlock.empty() || content.empty()) {
        return results;
    }

    // 1. Exact substring search
    size_t pos = 0;
    while (pos <= content.size()) {
        const size_t idx = content.find(findBlock, pos);
        if (idx == std::u16string::npos) break;
        const int32_t startOff = static_cast<int32_t>(idx);
        const int32_t len = static_cast<int32_t>(findBlock.size());
        const int32_t startLine = offsetToLine1Based(content, startOff);
        const int32_t endLine = offsetToLine1Based(content, std::max(startOff, startOff + len - 1));
        results.push_back(Occurrence{startOff, len, startLine, endLine, false});
        pos = idx + std::max<size_t>(1, findBlock.size());
    }

    if (!results.empty() || !flexibleIndent) {
        return results;
    }

    // 2. Flexible-indent line-by-line match (ignoring leading/trailing horizontal whitespace)
    const auto fileLines = splitLines(content);
    const auto needleLines = splitLines(findBlock);
    if (needleLines.empty() || needleLines.size() > fileLines.size()) {
        return results;
    }

    const size_t m = needleLines.size();
    const size_t n = fileLines.size();
    size_t i = 0;
    while (i + m <= n) {
        bool allMatch = true;
        for (size_t j = 0; j < m; ++j) {
            if (fileLines[i + j].trimmed != needleLines[j].trimmed) {
                allMatch = false;
                break;
            }
        }
        if (allMatch) {
            const int32_t startOff = fileLines[i].start;
            const int32_t endOff = fileLines[i + m - 1].end;
            results.push_back(Occurrence{
                startOff,
                endOff - startOff,
                static_cast<int32_t>(i + 1),
                static_cast<int32_t>(i + m),
                true
            });
            i += m;
        } else {
            ++i;
        }
    }

    return results;
}

std::vector<FuzzyCandidate> findFuzzyCandidates(
    const std::u16string& content,
    const std::u16string& findBlock,
    double minSimilarity,
    int32_t maxResults
) {
    std::vector<FuzzyCandidate> candidates;
    if (content.empty() || findBlock.empty() || maxResults <= 0) {
        return candidates;
    }

    const auto fileLines = splitLines(content);
    const auto needleLines = splitLines(findBlock);
    if (fileLines.empty() || needleLines.empty()) {
        return candidates;
    }

    const int32_t fCount = static_cast<int32_t>(fileLines.size());
    const int32_t nCount = static_cast<int32_t>(needleLines.size());

    // Pick up to 4 strongest anchor lines (longest non-empty trimmed lines)
    std::vector<int32_t> anchorIndices;
    for (int32_t i = 0; i < nCount; ++i) {
        if (!needleLines[static_cast<size_t>(i)].trimmed.empty()) {
            anchorIndices.push_back(i);
        }
    }
    std::sort(anchorIndices.begin(), anchorIndices.end(), [&](int32_t a, int32_t b) {
        return needleLines[static_cast<size_t>(a)].trimmed.size() >
               needleLines[static_cast<size_t>(b)].trimmed.size();
    });
    if (anchorIndices.size() > 4) {
        anchorIndices.resize(4);
    }
    if (anchorIndices.empty()) {
        return candidates;
    }

    std::unordered_set<int32_t> proposedStarts;
    for (int32_t anchorIdx : anchorIndices) {
        const auto& anchorText = needleLines[static_cast<size_t>(anchorIdx)].trimmed;
        for (int32_t fi = 0; fi < fCount; ++fi) {
            if (fileLines[static_cast<size_t>(fi)].trimmed.empty()) continue;
            const double sim = bigramSimilarity(fileLines[static_cast<size_t>(fi)].trimmed, anchorText);
            if (sim >= 0.50) {
                const int32_t estStart = std::max(0, fi - anchorIdx);
                for (int32_t delta = -2; delta <= 2; ++delta) {
                    const int32_t candStart = estStart + delta;
                    if (candStart >= 0 && candStart < fCount) {
                        proposedStarts.insert(candStart);
                    }
                }
            }
        }
    }

    // Fallback scan for smaller files so short blocks aren't missed
    if (proposedStarts.empty() && fCount <= 1500) {
        for (int32_t fi = 0; fi < fCount; ++fi) {
            proposedStarts.insert(fi);
        }
    }

    struct ScoredWindow {
        int32_t startIdx; // 0-based
        int32_t endIdx;   // 0-based inclusive
        double score;
    };
    std::vector<ScoredWindow> scored;
    scored.reserve(proposedStarts.size());

    for (int32_t startIdx : proposedStarts) {
        const int32_t endIdx = std::min(fCount - 1, startIdx + nCount - 1);
        const int32_t windowLen = endIdx - startIdx + 1;

        double weightedSum = 0.0;
        double totalWeight = 0.0;

        for (int32_t j = 0; j < nCount; ++j) {
            const auto& nTrim = needleLines[static_cast<size_t>(j)].trimmed;
            const double weight = static_cast<double>(std::max<size_t>(1, nTrim.size()));
            totalWeight += weight;

            double bestLineSim = 0.0;
            // Allow +-1 line shift inside window to handle inserted/deleted lines gracefully
            for (int32_t offset = -1; offset <= 1; ++offset) {
                const int32_t targetFi = startIdx + j + offset;
                if (targetFi >= startIdx && targetFi <= endIdx) {
                    const double lineSim = bigramSimilarity(
                        fileLines[static_cast<size_t>(targetFi)].trimmed,
                        nTrim
                    );
                    const double penalty = (offset == 0) ? 1.0 : 0.94;
                    bestLineSim = std::max(bestLineSim, lineSim * penalty);
                }
            }
            weightedSum += bestLineSim * weight;
        }

        // Mild coverage penalty if window is clipped at EOF
        const double coverage = static_cast<double>(windowLen) / static_cast<double>(nCount);
        const double finalScore = (totalWeight > 0.0) ? (weightedSum / totalWeight) * coverage : 0.0;
        if (finalScore >= minSimilarity) {
            scored.push_back(ScoredWindow{startIdx, endIdx, finalScore});
        }
    }

    std::sort(scored.begin(), scored.end(), [](const ScoredWindow& a, const ScoredWindow& b) {
        if (std::abs(a.score - b.score) > 1e-6) return a.score > b.score;
        return a.startIdx < b.startIdx;
    });

    // Keep top maxResults distinct (non-overlapping) candidates
    for (const auto& sw : scored) {
        bool overlaps = false;
        for (const auto& chosen : candidates) {
            const int32_t cStart = chosen.startLine - 1;
            const int32_t cEnd = chosen.endLine - 1;
            if (!(sw.endIdx < cStart || sw.startIdx > cEnd)) {
                overlaps = true;
                break;
            }
        }
        if (!overlaps) {
            const int32_t startOff = fileLines[static_cast<size_t>(sw.startIdx)].start;
            const int32_t endOff = fileLines[static_cast<size_t>(sw.endIdx)].end;
            const int32_t pct = std::min(100, std::max(0, static_cast<int32_t>(std::round(sw.score * 100.0))));
            candidates.push_back(FuzzyCandidate{
                sw.startIdx + 1,
                sw.endIdx + 1,
                startOff,
                endOff - startOff,
                pct
            });
            if (static_cast<int32_t>(candidates.size()) >= maxResults) {
                break;
            }
        }
    }

    return candidates;
}

LineDiffResult computeLineDiff(
    const std::u16string& fileLine,
    const std::u16string& findLine
) {
    LineDiffResult result;
    result.leadingWhitespaceDelta = measureIndentColumns(fileLine) - measureIndentColumns(findLine);
    result.hasGhostChars = containsGhostChar(fileLine) || containsGhostChar(findLine);

    // Trailing whitespace diff check
    size_t fileTrail = 0;
    while (fileTrail < fileLine.size() && isHorizWs(fileLine[fileLine.size() - 1 - fileTrail])) {
        ++fileTrail;
    }
    size_t findTrail = 0;
    while (findTrail < findLine.size() && isHorizWs(findLine[findLine.size() - 1 - findTrail])) {
        ++findTrail;
    }
    result.trailingWhitespaceDiff = (fileTrail != findTrail);

    // Internal whitespace only check
    const std::u16string fileCollapsed = collapseWs(fileLine);
    const std::u16string findCollapsed = collapseWs(findLine);
    result.internalWhitespaceOnly = (fileLine != findLine) && (fileCollapsed == findCollapsed);

    // Case-only diff check
    bool sameIgnoreCase = (fileLine.size() == findLine.size());
    if (sameIgnoreCase) {
        for (size_t i = 0; i < fileLine.size(); ++i) {
            if (toAsciiLower(fileLine[i]) != toAsciiLower(findLine[i])) {
                sameIgnoreCase = false;
                break;
            }
        }
    }
    result.caseOnlyDiff = (fileLine != findLine) && sameIgnoreCase;

    // First diff column
    const size_t minLen = std::min(fileLine.size(), findLine.size());
    size_t prefix = 0;
    while (prefix < minLen && fileLine[prefix] == findLine[prefix]) {
        ++prefix;
    }
    if (prefix == fileLine.size() && prefix == findLine.size()) {
        result.firstDiffColumn = -1;
        if (!fileLine.empty()) {
            result.segments.push_back(DiffSegment{DiffOp::EQ, fileLine});
        }
        return result;
    }
    result.firstDiffColumn = static_cast<int32_t>(prefix);

    // Common suffix after prefix
    size_t suffix = 0;
    while (suffix < (fileLine.size() - prefix) &&
           suffix < (findLine.size() - prefix) &&
           fileLine[fileLine.size() - 1 - suffix] == findLine[findLine.size() - 1 - suffix]) {
        ++suffix;
    }

    const std::u16string midA = fileLine.substr(prefix, fileLine.size() - prefix - suffix);
    const std::u16string midB = findLine.substr(prefix, findLine.size() - prefix - suffix);

    auto appendSeg = [&](DiffOp op, char16_t ch) {
        if (!result.segments.empty() && result.segments.back().op == op) {
            result.segments.back().text.push_back(ch);
        } else {
            result.segments.push_back(DiffSegment{op, std::u16string(1, ch)});
        }
    };

    if (prefix > 0) {
        result.segments.push_back(DiffSegment{DiffOp::EQ, fileLine.substr(0, prefix)});
    }

    const size_t m = midA.size();
    const size_t n = midB.size();

    if (m == 0 && n > 0) {
        result.segments.push_back(DiffSegment{DiffOp::INS, midB});
    } else if (n == 0 && m > 0) {
        result.segments.push_back(DiffSegment{DiffOp::DEL, midA});
    } else if (m * n <= 262144) {
        // Exact Character-Level LCS DP
        std::vector<int32_t> dp((m + 1) * (n + 1), 0);
        const size_t stride = n + 1;
        for (size_t i = m; i-- > 0;) {
            for (size_t j = n; j-- > 0;) {
                if (midA[i] == midB[j]) {
                    dp[i * stride + j] = dp[(i + 1) * stride + (j + 1)] + 1;
                } else {
                    dp[i * stride + j] = std::max(
                        dp[(i + 1) * stride + j],
                        dp[i * stride + (j + 1)]
                    );
                }
            }
        }
        size_t i = 0;
        size_t j = 0;
        while (i < m && j < n) {
            if (midA[i] == midB[j]) {
                appendSeg(DiffOp::EQ, midA[i]);
                ++i;
                ++j;
            } else if (dp[(i + 1) * stride + j] >= dp[i * stride + (j + 1)]) {
                appendSeg(DiffOp::DEL, midA[i]);
                ++i;
            } else {
                appendSeg(DiffOp::INS, midB[j]);
                ++j;
            }
        }
        while (i < m) {
            appendSeg(DiffOp::DEL, midA[i++]);
        }
        while (j < n) {
            appendSeg(DiffOp::INS, midB[j++]);
        }
    } else {
        // Guarded fallback for extremely long minified lines
        result.segments.push_back(DiffSegment{DiffOp::DEL, midA});
        result.segments.push_back(DiffSegment{DiffOp::INS, midB});
    }

    if (suffix > 0) {
        const std::u16string sufText = fileLine.substr(fileLine.size() - suffix);
        if (!result.segments.empty() && result.segments.back().op == DiffOp::EQ) {
            result.segments.back().text += sufText;
        } else {
            result.segments.push_back(DiffSegment{DiffOp::EQ, sufText});
        }
    }

    return result;
}

bool isBracketBalanced(const std::u16string& text) {
    const BracketState st = analyzeBrackets(text);
    return !st.dippedNegative && st.curly == 0 && st.paren == 0 && st.square == 0;
}

AutoFixResult autoFixFindBlock(
    const std::u16string& content,
    int32_t startLine1Based,
    int32_t endLine1Based
) {
    AutoFixResult out;
    const auto fileLines = splitLines(content);
    if (fileLines.empty()) {
        out.fixedFindBlock = u"";
        out.healedStartLine = 1;
        out.healedEndLine = 1;
        out.wasBracketHealed = false;
        out.contextLinesExpanded = 0;
        out.resultingMatchCount = 0;
        return out;
    }

    const int32_t totalLines = static_cast<int32_t>(fileLines.size());
    int32_t sIdx = std::max(0, std::min(totalLines - 1, startLine1Based - 1));
    int32_t eIdx = std::max(sIdx, std::min(totalLines - 1, endLine1Based - 1));

    auto sliceRange = [&](int32_t a, int32_t b) -> std::u16string {
        const int32_t startOff = fileLines[static_cast<size_t>(a)].start;
        const int32_t endOff = fileLines[static_cast<size_t>(b)].end;
        return content.substr(static_cast<size_t>(startOff), static_cast<size_t>(endOff - startOff));
    };

    bool bracketHealed = false;
    std::u16string candidate = sliceRange(sIdx, eIdx);
    if (!isBracketBalanced(candidate)) {
        // Try healing clipped opening/closing brace lines up to +-3 lines
        bool foundBalanced = false;
        for (int32_t radius = 1; radius <= 3 && !foundBalanced; ++radius) {
            // Try expanding end downward first (clipped closing brace)
            for (int32_t dDown = 0; dDown <= radius && !foundBalanced; ++dDown) {
                for (int32_t dUp = 0; dUp <= radius && !foundBalanced; ++dUp) {
                    if (dDown == 0 && dUp == 0) continue;
                    const int32_t ns = std::max(0, sIdx - dUp);
                    const int32_t ne = std::min(totalLines - 1, eIdx + dDown);
                    const std::u16string testSlice = sliceRange(ns, ne);
                    if (isBracketBalanced(testSlice)) {
                        sIdx = ns;
                        eIdx = ne;
                        candidate = testSlice;
                        bracketHealed = true;
                        foundBalanced = true;
                    }
                }
            }
        }
    }

    // Symmetrically expand context (up to 4 lines each side) until matches == 1
    int32_t expanded = 0;
    auto occs = findOccurrences(content, candidate, true);
    while (occs.size() > 1 && expanded < 4) {
        const int32_t ns = std::max(0, sIdx - 1);
        const int32_t ne = std::min(totalLines - 1, eIdx + 1);
        if (ns == sIdx && ne == eIdx) break;
        sIdx = ns;
        eIdx = ne;
        ++expanded;
        candidate = sliceRange(sIdx, eIdx);
        occs = findOccurrences(content, candidate, true);
    }

    out.fixedFindBlock = candidate;
    out.healedStartLine = sIdx + 1;
    out.healedEndLine = eIdx + 1;
    out.wasBracketHealed = bracketHealed;
    out.contextLinesExpanded = expanded;
    out.resultingMatchCount = static_cast<int32_t>(occs.size());
    return out;
}

std::u16string applyProportionalIndent(
    const std::u16string& matchedFileBlock,
    const std::u16string& originalFindBlock,
    const std::u16string& replaceBlock
) {
    if (replaceBlock.empty()) return replaceBlock;

    const auto fileLines = splitLines(matchedFileBlock);
    const auto findLines = splitLines(originalFindBlock);
    const auto replLines = splitLines(replaceBlock);

    const int32_t fileBaseIndent = firstNonEmptyIndentCols(fileLines);
    const int32_t findBaseIndent = firstNonEmptyIndentCols(findLines);
    const int32_t delta = fileBaseIndent - findBaseIndent;
    if (delta == 0) {
        return replaceBlock;
    }

    const bool preferTabs = usesTabsForIndent(matchedFileBlock);
    std::u16string out;
    out.reserve(replaceBlock.size() + replLines.size() * 4);

    for (size_t i = 0; i < replLines.size(); ++i) {
        if (i > 0) out.push_back(u'\n');
        const auto& l = replLines[i];
        if (l.trimmed.empty()) {
            out += l.text;
        } else {
            const int32_t origCols = measureIndentColumns(l.text);
            const int32_t shiftedCols = std::max(0, origCols + delta);
            size_t contentStart = 0;
            while (contentStart < l.text.size() && isHorizWs(l.text[contentStart])) {
                ++contentStart;
            }
            out += makeIndent(shiftedCols, preferTabs);
            out += l.text.substr(contentStart);
        }
    }
    return out;
}

} // namespace patchforge
