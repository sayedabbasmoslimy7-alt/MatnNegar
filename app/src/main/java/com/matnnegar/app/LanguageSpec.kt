package com.matnnegar.app

data class LanguageSpec(
    val name: String,
    val displayName: String,
    val keywords: Set<String>,
    val lineComment: String? = null,
    val blockCommentStart: String? = null,
    val blockCommentEnd: String? = null,
    val stringDelimiters: List<String> = listOf("\"", "'"),
    val tripleQuoteDocstring: Boolean = false,
    val functionPattern: Regex? = null,
    val numberRegex: Regex = Regex("\\b(0[xX][0-9a-fA-F]+|0[bB][01]+|\\d+(\\.\\d+)?([eE][+-]?\\d+)?)\\b"),
    val operatorChars: String = "+-*/%=<>!&|^%~:;,.?",
    val supportsBacktickString: Boolean = false,
    val tagPattern: Regex? = null,
    val keyPattern: Regex? = null
)

object Languages {
    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "in", "return",
        "import", "from", "as", "try", "except", "finally", "with", "lambda",
        "yield", "pass", "break", "continue", "and", "or", "not", "is", "None",
        "True", "False", "async", "await", "global", "nonlocal", "raise",
        "assert", "del"
    )

    private val javaKeywords = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
        "class", "const", "continue", "default", "do", "double", "else", "enum",
        "extends", "final", "finally", "float", "for", "goto", "if", "implements",
        "import", "instanceof", "int", "interface", "long", "native", "new",
        "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
        "transient", "try", "void", "volatile", "while", "true", "false", "null",
        "var", "record", "sealed", "permits", "yield"
    )

    private val kotlinKeywords = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun",
        "if", "in", "interface", "is", "null", "object", "package", "return",
        "super", "this", "throw", "true", "try", "typealias", "typeof", "val",
        "var", "when", "while", "by", "catch", "constructor", "delegate", "dynamic",
        "field", "file", "finally", "get", "import", "init", "param", "property",
        "receiver", "set", "setparam", "where", "actual", "abstract", "annotation",
        "companion", "const", "crossinline", "data", "enum", "expect", "external",
        "final", "infix", "inline", "inner", "internal", "lateinit", "noinline",
        "open", "operator", "out", "override", "private", "protected", "public",
        "reified", "sealed", "suspend", "tailrec", "vararg"
    )

    private val jsKeywords = setOf(
        "var", "let", "const", "function", "return", "if", "else", "for", "while",
        "do", "switch", "case", "default", "break", "continue", "new", "delete",
        "typeof", "instanceof", "in", "of", "this", "class", "extends", "super",
        "import", "export", "from", "as", "try", "catch", "finally", "throw",
        "async", "await", "yield", "true", "false", "null", "undefined", "void"
    )

    private val cKeywords = setOf(
        "auto", "break", "case", "char", "const", "continue", "default", "do",
        "double", "else", "enum", "extern", "float", "for", "goto", "if", "int",
        "long", "register", "return", "short", "signed", "sizeof", "static",
        "struct", "switch", "typedef", "union", "unsigned", "void", "volatile",
        "while", "true", "false", "null", "nullptr"
    )

    private val cppKeywords = cKeywords + setOf(
        "class", "namespace", "template", "typename", "public", "private",
        "protected", "virtual", "override", "final", "new", "delete", "this",
        "using", "try", "catch", "throw", "auto", "constexpr", "decltype",
        "noexcept", "operator", "friend", "inline", "mutable", "explicit",
        "static_cast", "dynamic_cast", "reinterpret_cast", "const_cast"
    )

    private val goKeywords = setOf(
        "break", "case", "chan", "const", "continue", "default", "defer", "else",
        "fallthrough", "for", "func", "go", "goto", "if", "import", "interface",
        "map", "package", "range", "return", "select", "struct", "switch", "type",
        "var", "true", "false", "nil"
    )

    private val rustKeywords = setOf(
        "as", "async", "await", "break", "const", "continue", "crate", "dyn",
        "else", "enum", "extern", "false", "fn", "for", "if", "impl", "in", "let",
        "loop", "match", "mod", "move", "mut", "pub", "ref", "return", "self",
        "Self", "static", "struct", "super", "trait", "true", "type", "unsafe",
        "use", "where", "while"
    )

    private val phpKeywords = setOf(
        "abstract", "and", "array", "as", "break", "callable", "case", "catch",
        "class", "clone", "const", "continue", "declare", "default", "die", "do",
        "echo", "else", "elseif", "empty", "enddeclare", "endfor", "endforeach",
        "endif", "endswitch", "endwhile", "eval", "exit", "extends", "final",
        "finally", "fn", "for", "foreach", "function", "global", "goto", "if",
        "implements", "include", "include_once", "instanceof", "insteadof",
        "interface", "isset", "list", "match", "namespace", "new", "or", "print",
        "private", "protected", "public", "readonly", "require", "require_once",
        "return", "static", "switch", "throw", "trait", "try", "unset", "use",
        "var", "while", "xor", "yield", "true", "false", "null"
    )

    private val rubyKeywords = setOf(
        "BEGIN", "END", "alias", "and", "begin", "break", "case", "class", "def",
        "defined?", "do", "else", "elsif", "end", "ensure", "false", "for", "if",
        "in", "module", "next", "nil", "not", "or", "redo", "rescue", "retry",
        "return", "self", "super", "then", "true", "undef", "unless", "until",
        "when", "while", "yield"
    )

    private val sqlKeywords = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET",
        "DELETE", "CREATE", "TABLE", "DROP", "ALTER", "INDEX", "JOIN", "LEFT",
        "RIGHT", "INNER", "OUTER", "ON", "AS", "AND", "OR", "NOT", "NULL", "IS",
        "IN", "LIKE", "BETWEEN", "ORDER", "BY", "GROUP", "HAVING", "LIMIT",
        "OFFSET", "UNION", "ALL", "DISTINCT", "COUNT", "SUM", "AVG", "MIN", "MAX",
        "PRIMARY", "KEY", "FOREIGN", "REFERENCES", "DEFAULT", "UNIQUE", "CHECK",
        "CASCADE", "CONSTRAINT", "TRUE", "FALSE", "WITH"
    )

    private val bashKeywords = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done",
        "case", "esac", "in", "function", "select", "time", "return", "exit",
        "export", "local", "readonly", "declare", "unset", "shift", "source",
        "alias", "unalias", "echo", "printf", "read", "test", "true", "false"
    )

    private val yamlKeywords = setOf(
        "true", "false", "null", "yes", "no", "on", "off"
    )

    private val mdKeywords = setOf(
        "TODO", "FIXME", "NOTE", "WARNING"
    )

    private val pythonSpec = LanguageSpec(
        name = "python",
        displayName = "Python",
        keywords = pythonKeywords,
        lineComment = "#",
        blockCommentStart = null,
        blockCommentEnd = null,
        stringDelimiters = listOf("\"\"\"", "'''", "\"", "'"),
        tripleQuoteDocstring = true,
        functionPattern = Regex("(?<=\\bdef\\s)\\w+")
    )

    private val javaSpec = LanguageSpec(
        name = "java",
        displayName = "Java",
        keywords = javaKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val kotlinSpec = LanguageSpec(
        name = "kotlin",
        displayName = "Kotlin",
        keywords = kotlinKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"\"\"", "\"", "'"),
        tripleQuoteDocstring = true,
        functionPattern = Regex("(?<=\\bfun\\s)\\w+")
    )

    private val jsonSpec = LanguageSpec(
        name = "json",
        displayName = "JSON",
        keywords = setOf("true", "false", "null"),
        stringDelimiters = listOf("\""),
        keyPattern = Regex("\"[^\"]+\"(?=\\s*:)")
    )

    private val htmlSpec = LanguageSpec(
        name = "html",
        displayName = "HTML",
        keywords = emptySet(),
        blockCommentStart = "<!--",
        blockCommentEnd = "-->",
        stringDelimiters = listOf("\"", "'"),
        tagPattern = Regex("</?[A-Za-z][A-Za-z0-9-]*")
    )

    private val xmlSpec = LanguageSpec(
        name = "xml",
        displayName = "XML",
        keywords = emptySet(),
        blockCommentStart = "<!--",
        blockCommentEnd = "-->",
        stringDelimiters = listOf("\"", "'"),
        tagPattern = Regex("</?[A-Za-z][A-Za-z0-9:_-]*")
    )

    private val sqlSpec = LanguageSpec(
        name = "sql",
        displayName = "SQL",
        keywords = sqlKeywords,
        lineComment = "--",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("'", "\"")
    )

    private val jsSpec = LanguageSpec(
        name = "javascript",
        displayName = "JavaScript",
        keywords = jsKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'", "`"),
        supportsBacktickString = true,
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val bashSpec = LanguageSpec(
        name = "bash",
        displayName = "Bash",
        keywords = bashKeywords,
        lineComment = "#",
        stringDelimiters = listOf("\"", "'")
    )

    private val cSpec = LanguageSpec(
        name = "c",
        displayName = "C",
        keywords = cKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val cppSpec = LanguageSpec(
        name = "cpp",
        displayName = "C++",
        keywords = cppKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val goSpec = LanguageSpec(
        name = "go",
        displayName = "Go",
        keywords = goKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'", "`"),
        supportsBacktickString = true,
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val rustSpec = LanguageSpec(
        name = "rust",
        displayName = "Rust",
        keywords = rustKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("(?<=\\bfn\\s)\\w+")
    )

    private val phpSpec = LanguageSpec(
        name = "php",
        displayName = "PHP",
        keywords = phpKeywords,
        lineComment = "//",
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("\\b\\w+(?=\\s*\\()")
    )

    private val rubySpec = LanguageSpec(
        name = "ruby",
        displayName = "Ruby",
        keywords = rubyKeywords,
        lineComment = "#",
        stringDelimiters = listOf("\"", "'"),
        functionPattern = Regex("(?<=\\bdef\\s)\\w+")
    )

    private val cssSpec = LanguageSpec(
        name = "css",
        displayName = "CSS",
        keywords = setOf("important", "media", "keyframes", "import", "charset", "font-face"),
        blockCommentStart = "/*",
        blockCommentEnd = "*/",
        stringDelimiters = listOf("\"", "'"),
        keyPattern = Regex("[A-Za-z-]+(?=\\s*:)")
    )

    private val yamlSpec = LanguageSpec(
        name = "yaml",
        displayName = "YAML",
        keywords = yamlKeywords,
        lineComment = "#",
        stringDelimiters = listOf("\"", "'"),
        keyPattern = Regex("^[ \\t]*[A-Za-z0-9_.-]+(?=\\s*:)")
    )

    private val markdownSpec = LanguageSpec(
        name = "markdown",
        displayName = "Markdown",
        keywords = mdKeywords,
        stringDelimiters = listOf("`", "\"", "'")
    )

    private val map: Map<String, LanguageSpec> = mapOf(
        "python" to pythonSpec,
        "py" to pythonSpec,
        "پایتون" to pythonSpec,
        "java" to javaSpec,
        "جاوا" to javaSpec,
        "kotlin" to kotlinSpec,
        "kt" to kotlinSpec,
        "کاتلین" to kotlinSpec,
        "json" to jsonSpec,
        "html" to htmlSpec,
        "xml" to xmlSpec,
        "sql" to sqlSpec,
        "js" to jsSpec,
        "javascript" to jsSpec,
        "جاوااسکریپت" to jsSpec,
        "bash" to bashSpec,
        "sh" to bashSpec,
        "shell" to bashSpec,
        "بش" to bashSpec,
        "c" to cSpec,
        "cpp" to cppSpec,
        "c++" to cppSpec,
        "cxx" to cppSpec,
        "سی‌پلاس‌پلاس" to cppSpec,
        "go" to goSpec,
        "golang" to goSpec,
        "rust" to rustSpec,
        "rs" to rustSpec,
        "php" to phpSpec,
        "ruby" to rubySpec,
        "rb" to rubySpec,
        "css" to cssSpec,
        "yaml" to yamlSpec,
        "yml" to yamlSpec,
        "md" to markdownSpec,
        "markdown" to markdownSpec
    )

    fun lookup(title: String?): LanguageSpec? {
        if (title == null) return null
        val t = title.trim().lowercase()
        if (t.isEmpty()) return null
        return map[t] ?: map[t.trimEnd('1', '2', '3', '4', '5', '6', '7', '8', '9', '0')]
    }

    fun isKnownLanguage(title: String?): Boolean = lookup(title) != null

    fun knownNames(): List<String> = map.keys.sorted()
}