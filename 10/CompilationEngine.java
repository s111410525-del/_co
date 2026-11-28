import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class CompilationEngine {
    private static final Set<String> STATEMENT_KEYWORDS = new HashSet<>(
            Arrays.asList("let", "if", "while", "do", "return"));
    private static final Set<String> OPERATORS = new HashSet<>(
            Arrays.asList("+", "-", "*", "/", "&", "|", "<", ">", "="));
    private static final Set<String> UNARY_OPERATORS = new HashSet<>(Arrays.asList("-", "~"));

    private final JackTokenizer tokenizer;
    private final BufferedWriter writer;
    private int indent;

    public CompilationEngine(Path input, Path output) throws IOException {
        this.tokenizer = new JackTokenizer(input);
        this.writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8);
        this.indent = 0;
        this.tokenizer.advance();
    }

    public void compileClass() throws IOException {
        open("class");
        expectKeyword("class");
        expectType();
        expectSymbol("{");
        while (isCurrent("field", "static")) {
            compileClassVarDec();
        }
        while (isCurrent("constructor", "function", "method")) {
            compileSubroutine();
        }
        expectSymbol("}");
        close("class");
        if (tokenizer.hasCurrent()) {
            throw new IllegalStateException("Unexpected token after class: " + tokenizer.value());
        }
    }

    public void close() throws IOException {
        writer.close();
    }

    private void compileClassVarDec() throws IOException {
        open("classVarDec");
        expectKeyword("static", "field");
        expectType();
        expectName();
        while (isCurrent(",")) {
            expectSymbol(",");
            expectName();
        }
        expectSymbol(";");
        close("classVarDec");
    }

    private void compileSubroutine() throws IOException {
        open("subroutineDec");
        expectKeyword("constructor", "function", "method");
        expectType();
        expectName();
        expectSymbol("(");
        compileParameterList();
        expectSymbol(")");
        compileSubroutineBody();
        close("subroutineDec");
    }

    private void compileParameterList() throws IOException {
        open("parameterList");
        if (!isCurrent(")")) {
            expectType();
            expectName();
            while (isCurrent(",")) {
                expectSymbol(",");
                expectType();
                expectName();
            }
        }
        close("parameterList");
    }

    private void compileSubroutineBody() throws IOException {
        open("subroutineBody");
        expectSymbol("{");
        while (isCurrent("var")) {
            compileVarDec();
        }
        compileStatements();
        expectSymbol("}");
        close("subroutineBody");
    }

    private void compileVarDec() throws IOException {
        open("varDec");
        expectKeyword("var");
        expectType();
        expectName();
        while (isCurrent(",")) {
            expectSymbol(",");
            expectName();
        }
        expectSymbol(";");
        close("varDec");
    }

    private void compileStatements() throws IOException {
        open("statements");
        while (STATEMENT_KEYWORDS.contains(currentValue())) {
            String keyword = currentValue();
            if ("let".equals(keyword)) {
                compileLet();
            } else if ("if".equals(keyword)) {
                compileIf();
            } else if ("while".equals(keyword)) {
                compileWhile();
            } else if ("do".equals(keyword)) {
                compileDo();
            } else {
                compileReturn();
            }
        }
        close("statements");
    }

    private void compileLet() throws IOException {
        open("letStatement");
        expectKeyword("let");
        expectName();
        if (isCurrent("[")) {
            expectSymbol("[");
            compileExpression();
            expectSymbol("]");
        }
        expectSymbol("=");
        compileExpression();
        expectSymbol(";");
        close("letStatement");
    }

    private void compileIf() throws IOException {
        open("ifStatement");
        expectKeyword("if");
        expectSymbol("(");
        compileExpression();
        expectSymbol(")");
        expectSymbol("{");
        compileStatements();
        expectSymbol("}");
        if (isCurrent("else")) {
            expectKeyword("else");
            expectSymbol("{");
            compileStatements();
            expectSymbol("}");
        }
        close("ifStatement");
    }

    private void compileWhile() throws IOException {
        open("whileStatement");
        expectKeyword("while");
        expectSymbol("(");
        compileExpression();
        expectSymbol(")");
        expectSymbol("{");
        compileStatements();
        expectSymbol("}");
        close("whileStatement");
    }

    private void compileDo() throws IOException {
        open("doStatement");
        expectKeyword("do");
        compileCall();
        expectSymbol(";");
        close("doStatement");
    }

    private void compileReturn() throws IOException {
        open("returnStatement");
        expectKeyword("return");
        if (!isCurrent(";")) {
            compileExpression();
        }
        expectSymbol(";");
        close("returnStatement");
    }

    private void compileExpression() throws IOException {
        open("expression");
        compileTerm();
        while (OPERATORS.contains(currentValue())) {
            expectSymbol(currentValue());
            compileTerm();
        }
        close("expression");
    }

    private void compileTerm() throws IOException {
        open("term");
        JackTokenizer.TokenType type = tokenizer.tokenType();
        String value = tokenizer.value();
        if (type == JackTokenizer.TokenType.IDENTIFIER) {
            expectName();
            if (isCurrent("[")) {
                expectSymbol("[");
                compileExpression();
                expectSymbol("]");
            } else if (isCurrent("(", ".")) {
                compileCallTail();
            }
        } else if (type == JackTokenizer.TokenType.SYMBOL && "(".equals(value)) {
            expectSymbol("(");
            compileExpression();
            expectSymbol(")");
        } else if (type == JackTokenizer.TokenType.SYMBOL && UNARY_OPERATORS.contains(value)) {
            expectSymbol(value);
            compileTerm();
        } else if (type == JackTokenizer.TokenType.INTEGER_CONSTANT
                || type == JackTokenizer.TokenType.STRING_CONSTANT
                || type == JackTokenizer.TokenType.KEYWORD) {
            emitToken();
        } else {
            throw new IllegalStateException("Unexpected term: " + value);
        }
        close("term");
    }

    private void compileCall() throws IOException {
        String firstName = tokenizer.identifier();
        expectName();
        compileCallTail();
    }

    private void compileCallTail() throws IOException {
        if (isCurrent(".")) {
            expectSymbol(".");
            expectName();
        }
        expectSymbol("(");
        compileExpressionList();
        expectSymbol(")");
    }

    private void compileExpressionList() throws IOException {
        open("expressionList");
        if (!isCurrent(")")) {
            compileExpression();
            while (isCurrent(",")) {
                expectSymbol(",");
                compileExpression();
            }
        }
        close("expressionList");
    }

    private void expectType() throws IOException {
        JackTokenizer.TokenType type = tokenizer.tokenType();
        if (type != JackTokenizer.TokenType.KEYWORD && type != JackTokenizer.TokenType.IDENTIFIER) {
            throw new IllegalStateException("Expected type but found: " + tokenizer.value());
        }
        emitToken();
    }

    private void expectName() throws IOException {
        if (tokenizer.tokenType() != JackTokenizer.TokenType.IDENTIFIER) {
            throw new IllegalStateException("Expected identifier but found: " + tokenizer.value());
        }
        emitToken();
    }

    private void expectKeyword(String... keywords) throws IOException {
        String value = tokenizer.value();
        if (tokenizer.tokenType() != JackTokenizer.TokenType.KEYWORD
                || !Arrays.asList(keywords).contains(value)) {
            throw new IllegalStateException("Expected keyword " + Arrays.toString(keywords)
                    + " but found: " + value);
        }
        emitToken();
    }

    private void expectSymbol(String symbol) throws IOException {
        if (tokenizer.tokenType() != JackTokenizer.TokenType.SYMBOL
                || !symbol.equals(tokenizer.value())) {
            throw new IllegalStateException("Expected symbol '" + symbol
                    + "' but found: " + tokenizer.value());
        }
        emitToken();
    }

    private String currentValue() {
        return tokenizer.hasCurrent() ? tokenizer.value() : null;
    }

    private boolean isCurrent(String... values) {
        String value = currentValue();
        return value != null && Arrays.asList(values).contains(value);
    }

    private void emitToken() throws IOException {
        line(tokenizer.currentXml());
        tokenizer.advance();
    }

    private void open(String tag) throws IOException {
        line("<" + tag + ">");
        indent++;
    }

    private void close(String tag) throws IOException {
        indent--;
        line("</" + tag + ">");
    }

    private void line(String text) throws IOException {
        for (int i = 0; i < indent; i++) {
            writer.write("  ");
        }
        writer.write(text);
        writer.newLine();
    }
}
