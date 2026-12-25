package com.halilozel.codeblockview

/** Lightweight display tokenizer, not a compiler. Ranges never modify the original code. */
object KotlinSyntax {
    enum class Kind { COMMENT, STRING, KEYWORD, NUMBER, ANNOTATION }
    data class Token(val start: Int, val end: Int, val kind: Kind)

    private val keywords = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if",
        "in", "interface", "is", "null", "object", "package", "return", "super", "this",
        "throw", "true", "try", "typealias", "typeof", "val", "var", "when", "while",
        "by", "catch", "constructor", "delegate", "dynamic", "field", "file", "finally",
        "get", "import", "init", "param", "property", "receiver", "set", "setparam",
        "where", "actual", "abstract", "annotation", "companion", "const", "crossinline",
        "data", "enum", "expect", "external", "final", "infix", "inline", "inner",
        "internal", "lateinit", "noinline", "open", "operator", "out", "override",
        "private", "protected", "public", "reified", "sealed", "suspend", "tailrec",
        "vararg", "value",
    )

    fun tokens(source: String): List<Token> = buildList {
        var i = 0
        while (i < source.length) {
            val start = i
            val kind: Kind?
            when {
                source.startsWith("//", i) -> {
                    i = source.indexOf('\n', i).let { if (it < 0) source.length else it }
                    kind = Kind.COMMENT
                }
                source.startsWith("/*", i) -> {
                    var depth = 1
                    i += 2
                    while (i < source.length && depth > 0) {
                        when {
                            source.startsWith("/*", i) -> { depth++; i += 2 }
                            source.startsWith("*/", i) -> { depth--; i += 2 }
                            else -> i++
                        }
                    }
                    kind = Kind.COMMENT
                }
                source[i] == '"' || source[i] == '\'' -> {
                    i = endOfString(source, i)
                    kind = Kind.STRING
                }
                source[i] == '`' -> {
                    // A name such as `is ready`. It ends on its own line.
                    i = source.indexOfAny(charArrayOf('`', '\n'), i + 1).let { if (it < 0) source.length else it + 1 }
                    kind = null
                }
                source[i] == '@' -> {
                    i++
                    while (i < source.length && (source[i].isLetterOrDigit() || source[i] in "_.:")) i++
                    kind = Kind.ANNOTATION
                }
                source[i].isLetter() || source[i] == '_' -> {
                    i++
                    while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_')) i++
                    kind = if (source.substring(start, i) in keywords) Kind.KEYWORD else null
                }
                source[i].isDigit() -> {
                    i = endOfNumber(source, i)
                    kind = Kind.NUMBER
                }
                else -> { i++; kind = null }
            }
            if (kind != null) add(Token(start, i, kind))
        }
    }

    /** Where the string or character that starts at [start] ends. An unfinished one ends with its line. */
    private fun endOfString(source: String, start: Int): Int {
        val isRaw = source.startsWith(RAW_QUOTES, start)
        val quote = source[start]
        var i = start + if (isRaw) RAW_QUOTES.length else 1
        while (i < source.length) {
            when {
                isRaw && source.startsWith(RAW_QUOTES, i) -> {
                    i += RAW_QUOTES.length
                    // Quotes right before the closing ones belong to the text: """say "hi""""
                    while (i < source.length && source[i] == '"') i++
                    return i
                }
                !isRaw && source[i] == quote -> return i + 1
                !isRaw && source[i] == '\n' -> return i
                !isRaw && source[i] == '\\' -> i += 2
                quote == '"' && source.startsWith("\${", i) -> i = endOfTemplate(source, i + 2)
                else -> i++
            }
        }
        return source.length
    }

    /** Skips the code of a template, which can hold strings and braces of its own: "${names["a"]}" */
    private fun endOfTemplate(source: String, start: Int): Int {
        var depth = 1
        var i = start
        while (i < source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> if (--depth == 0) return i + 1
                '"', '\'' -> {
                    i = endOfString(source, i)
                    continue
                }
            }
            i++
        }
        return source.length
    }

    /** Covers 1_000, 0xFF, 2.5f and 1e-3, but only the first number of the range 1..9 and of the call 5.toString(). */
    private fun endOfNumber(source: String, start: Int): Int {
        val isHexOrBinary = source.startsWith("0x", start, ignoreCase = true) || source.startsWith("0b", start, ignoreCase = true)
        var i = start
        while (i < source.length) {
            val next = source.getOrNull(i + 1)
            i += when {
                source[i].isLetterOrDigit() || source[i] == '_' -> 1
                isHexOrBinary -> return i
                source[i] == '.' && next?.isDigit() == true -> 1
                source[i] in "+-" && source[i - 1] in "eE" && next?.isDigit() == true -> 1
                else -> return i
            }
        }
        return source.length
    }

    private const val RAW_QUOTES = "\"\"\""
}
