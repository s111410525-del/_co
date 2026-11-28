import java.io.IOException;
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

    private final JackTokenizer tokenizer;
    private final VMWriter writer;
    private final SymbolTable classTable = new SymbolTable();
    private final SymbolTable subroutineTable = new SymbolTable();
    private String className;
    private String subroutineKind;
    private int ifLabelCounter;
    private int whileLabelCounter;

    public CompilationEngine(Path input, Path output) throws IOException {
        this.tokenizer = new JackTokenizer(input);
        this.writer = new VMWriter(output);
        this.tokenizer.advance();
    }

    public void compileClass() throws IOException {
        expectKeyword("class");
        className = expectName();
        expectSymbol("{");
        while (isCurrent("field", "static")) {
            compileClassVarDec();
        }
        while (isCurrent("constructor", "function", "method")) {
            compileSubroutine();
        }
        expectSymbol("}");
        if (tokenizer.hasCurrent()) {
            throw new IllegalStateException("Unexpected token after class: " + tokenizer.value());
        }
    }

    public void close() throws IOException {
        writer.close();
    }

    private void compileClassVarDec() throws IOException {
        String kindWord = expectKeyword("static", "field");
        String type = expectType();
        String name = expectName();
        SymbolTable.Kind kind = "static".equals(kindWord)
                ? SymbolTable.Kind.STATIC : SymbolTable.Kind.FIELD;
        classTable.define(name, type, kind);
        while (isCurrent(",")) {
            expectSymbol(",");
            classTable.define(expectName(), type, kind);
        }
        expectSymbol(";");
    }

    private void compileSubroutine() throws IOException {
        subroutineTable.reset();
        ifLabelCounter = 0;
        whileLabelCounter = 0;
        subroutineKind = expectKeyword("constructor", "function", "method");
        expectType();
        String subroutineName = expectName();
        expectSymbol("(");
        if ("method".equals(subroutineKind)) {
            subroutineTable.define("this", className, SymbolTable.Kind.ARG);
        }
        compileParameterList();
        expectSymbol(")");
        expectSymbol("{");
        while (isCurrent("var")) {
            compileVarDec();
        }
        writer.writeFunction(className + "." + subroutineName,
                subroutineTable.varCount(SymbolTable.Kind.VAR));
        if ("constructor".equals(subroutineKind)) {
            writer.writePush("constant", classTable.varCount(SymbolTable.Kind.FIELD));
            writer.writeCall("Memory.alloc", 1);
            writer.writePop("pointer", 0);
        } else if ("method".equals(subroutineKind)) {
            writer.writePush("argument", 0);
            writer.writePop("pointer", 0);
        }
        compileStatements();
        expectSymbol("}");
    }

    private void compileParameterList() throws IOException {
        if (!isCurrent(")")) {
            String type = expectType();
            subroutineTable.define(expectName(), type, SymbolTable.Kind.ARG);
            while (isCurrent(",")) {
                expectSymbol(",");
                type = expectType();
                subroutineTable.define(expectName(), type, SymbolTable.Kind.ARG);
            }
        }
    }

    private void compileVarDec() throws IOException {
        expectKeyword("var");
        String type = expectType();
        String name = expectName();
        subroutineTable.define(name, type, SymbolTable.Kind.VAR);
        while (isCurrent(",")) {
            expectSymbol(",");
            subroutineTable.define(expectName(), type, SymbolTable.Kind.VAR);
        }
        expectSymbol(";");
    }

    private void compileStatements() throws IOException {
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
    }

    private void compileLet() throws IOException {
        expectKeyword("let");
        String name = expectName();
        if (isCurrent("[")) {
            expectSymbol("[");
            compileExpression();
            writePushFor(name);
            writer.writeArithmetic("add");
            expectSymbol("]");
            expectSymbol("=");
            compileExpression();
            writer.writePop("temp", 0);
            writer.writePop("pointer", 1);
            writer.writePush("temp", 0);
            writer.writePop("that", 0);
        } else {
            expectSymbol("=");
            compileExpression();
            writePopFor(name);
        }
        expectSymbol(";");
    }

    private void compileIf() throws IOException {
        expectKeyword("if");
        expectSymbol("(");
        compileExpression();
        expectSymbol(")");
        expectSymbol("{");
        int id = ifLabelCounter++;
        writer.writeIf("IF_TRUE" + id);
        writer.writeGoto("IF_FALSE" + id);
        writer.writeLabel("IF_TRUE" + id);
        compileStatements();
        expectSymbol("}");
        if (isCurrent("else")) {
            expectKeyword("else");
            expectSymbol("{");
            writer.writeGoto("IF_END" + id);
            writer.writeLabel("IF_FALSE" + id);
            compileStatements();
            expectSymbol("}");
            writer.writeLabel("IF_END" + id);
        } else {
            writer.writeLabel("IF_FALSE" + id);
        }
    }

    private void compileWhile() throws IOException {
        expectKeyword("while");
        expectSymbol("(");
        int id = whileLabelCounter++;
        writer.writeLabel("WHILE_EXP" + id);
        compileExpression();
        writer.writeArithmetic("not");
        writer.writeIf("WHILE_END" + id);
        expectSymbol(")");
        expectSymbol("{");
        compileStatements();
        expectSymbol("}");
        writer.writeGoto("WHILE_EXP" + id);
        writer.writeLabel("WHILE_END" + id);
    }

    private void compileDo() throws IOException {
        expectKeyword("do");
        compileCall();
        writer.writePop("temp", 0);
        expectSymbol(";");
    }

    private void compileReturn() throws IOException {
        expectKeyword("return");
        if (isCurrent(";")) {
            writer.writePush("constant", 0);
        } else {
            compileExpression();
        }
        writer.writeReturn();
        expectSymbol(";");
    }

    private void compileExpression() throws IOException {
        compileTerm();
        while (OPERATORS.contains(currentValue())) {
            String operator = currentValue();
            expectSymbol(operator);
            compileTerm();
            writeOperator(operator);
        }
    }

    private void compileTerm() throws IOException {
        JackTokenizer.TokenType type = tokenizer.tokenType();
        String value = tokenizer.value();
        if (type == JackTokenizer.TokenType.INTEGER_CONSTANT) {
            int number = tokenizer.intVal();
            expectToken();
            writer.writePush("constant", number);
        } else if (type == JackTokenizer.TokenType.STRING_CONSTANT) {
            String text = tokenizer.stringVal();
            expectToken();
            writeString(text);
        } else if (type == JackTokenizer.TokenType.KEYWORD) {
            expectKeyword(value);
            if ("true".equals(value)) {
                writer.writePush("constant", 0);
                writer.writeArithmetic("not");
            } else if ("false".equals(value) || "null".equals(value)) {
                writer.writePush("constant", 0);
            } else if ("this".equals(value)) {
                writer.writePush("pointer", 0);
            } else {
                throw new IllegalStateException("Unexpected keyword in expression: " + value);
            }
        } else if (type == JackTokenizer.TokenType.IDENTIFIER) {
            String name = expectName();
            if (isCurrent("[")) {
                expectSymbol("[");
                compileExpression();
                writePushFor(name);
                writer.writeArithmetic("add");
                expectSymbol("]");
                writer.writePop("pointer", 1);
                writer.writePush("that", 0);
            } else if (isCurrent("(", ".")) {
                compileCallTail(name);
            } else {
                writePushFor(name);
            }
        } else if (type == JackTokenizer.TokenType.SYMBOL && "(".equals(value)) {
            expectSymbol("(");
            compileExpression();
            expectSymbol(")");
        } else if (type == JackTokenizer.TokenType.SYMBOL && "-".equals(value)) {
            expectSymbol("-");
            compileTerm();
            writer.writeArithmetic("neg");
        } else if (type == JackTokenizer.TokenType.SYMBOL && "~".equals(value)) {
            expectSymbol("~");
            compileTerm();
            writer.writeArithmetic("not");
        } else {
            throw new IllegalStateException("Unexpected term: " + value);
        }
    }

    private void compileCall() throws IOException {
        compileCallTail(expectName());
    }

    private void compileCallTail(String firstName) throws IOException {
        if (isCurrent(".")) {
            expectSymbol(".");
            String subroutineName = expectName();
            SymbolTable.Symbol receiver = subroutineTable.resolve(firstName);
            if (receiver == null) {
                receiver = classTable.resolve(firstName);
            }
            String callName;
            int nArgs;
            if (receiver == null) {
                callName = firstName + "." + subroutineName;
                nArgs = 0;
            } else {
                writePush(receiver);
                callName = receiver.type + "." + subroutineName;
                nArgs = 1;
            }
            expectSymbol("(");
            nArgs += compileExpressionList();
            expectSymbol(")");
            writer.writeCall(callName, nArgs);
        } else {
            String subroutineName = firstName;
            expectSymbol("(");
            int nArgs = compileExpressionList();
            expectSymbol(")");
            if (!"function".equals(subroutineKind)) {
                writer.writePush("pointer", 0);
                nArgs++;
            }
            writer.writeCall(className + "." + subroutineName, nArgs);
        }
    }

    private int compileExpressionList() throws IOException {
        int count = 0;
        if (!isCurrent(")")) {
            compileExpression();
            count++;
            while (isCurrent(",")) {
                expectSymbol(",");
                compileExpression();
                count++;
            }
        }
        return count;
    }

    private void writeString(String text) throws IOException {
        writer.writePush("constant", text.length());
        writer.writeCall("String.new", 1);
        for (int i = 0; i < text.length(); i++) {
            writer.writePush("constant", (int) text.charAt(i));
            writer.writeCall("String.appendChar", 2);
        }
    }

    private void writeOperator(String operator) throws IOException {
        switch (operator) {
            case "+":
                writer.writeArithmetic("add");
                break;
            case "-":
                writer.writeArithmetic("sub");
                break;
            case "*":
                writer.writeCall("Math.multiply", 2);
                break;
            case "/":
                writer.writeCall("Math.divide", 2);
                break;
            case "&":
                writer.writeArithmetic("and");
                break;
            case "|":
                writer.writeArithmetic("or");
                break;
            case "<":
                writer.writeArithmetic("lt");
                break;
            case ">":
                writer.writeArithmetic("gt");
                break;
            case "=":
                writer.writeArithmetic("eq");
                break;
            default:
                throw new IllegalStateException("Unsupported operator: " + operator);
        }
    }

    private SymbolTable.Symbol resolve(String name) {
        SymbolTable.Symbol symbol = subroutineTable.resolve(name);
        if (symbol == null) {
            symbol = classTable.resolve(name);
        }
        if (symbol == null) {
            throw new IllegalArgumentException("Undefined symbol: " + name);
        }
        return symbol;
    }

    private void writePushFor(String name) throws IOException {
        writePush(resolve(name));
    }

    private void writePopFor(String name) throws IOException {
        SymbolTable.Symbol symbol = resolve(name);
        writer.writePop(segmentOf(symbol.kind), symbol.index);
    }

    private void writePush(SymbolTable.Symbol symbol) throws IOException {
        writer.writePush(segmentOf(symbol.kind), symbol.index);
    }

    private static String segmentOf(SymbolTable.Kind kind) {
        switch (kind) {
            case STATIC:
                return "static";
            case FIELD:
                return "this";
            case ARG:
                return "argument";
            case VAR:
                return "local";
            default:
                throw new IllegalArgumentException("Cannot map kind to segment: " + kind);
        }
    }

    private String expectType() throws IOException {
        JackTokenizer.TokenType type = tokenizer.tokenType();
        if (type != JackTokenizer.TokenType.KEYWORD && type != JackTokenizer.TokenType.IDENTIFIER) {
            throw new IllegalStateException("Expected type but found: " + tokenizer.value());
        }
        String value = tokenizer.value();
        expectToken();
        return value;
    }

    private String expectName() throws IOException {
        if (tokenizer.tokenType() != JackTokenizer.TokenType.IDENTIFIER) {
            throw new IllegalStateException("Expected identifier but found: " + tokenizer.value());
        }
        String value = tokenizer.value();
        expectToken();
        return value;
    }

    private String expectKeyword(String... keywords) throws IOException {
        String value = tokenizer.value();
        if (tokenizer.tokenType() != JackTokenizer.TokenType.KEYWORD
                || !Arrays.asList(keywords).contains(value)) {
            throw new IllegalStateException("Expected keyword " + Arrays.toString(keywords)
                    + " but found: " + value);
        }
        expectToken();
        return value;
    }

    private void expectSymbol(String symbol) throws IOException {
        if (tokenizer.tokenType() != JackTokenizer.TokenType.SYMBOL
                || !symbol.equals(tokenizer.value())) {
            throw new IllegalStateException("Expected symbol '" + symbol
                    + "' but found: " + tokenizer.value());
        }
        expectToken();
    }

    private void expectToken() {
        tokenizer.advance();
    }

    private String currentValue() {
        return tokenizer.hasCurrent() ? tokenizer.value() : null;
    }

    private boolean isCurrent(String... values) {
        String value = currentValue();
        return value != null && Arrays.asList(values).contains(value);
    }
}
