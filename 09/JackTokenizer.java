import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class JackTokenizer {
    public enum TokenType {
        KEYWORD, SYMBOL, IDENTIFIER, INTEGER_CONSTANT, STRING_CONSTANT
    }

    private static final List<String> KEYWORDS = Arrays.asList(
            "class", "constructor", "function", "method",
            "field", "static", "var", "int", "char", "boolean", "void",
            "true", "false", "null", "this",
            "let", "do", "if", "else", "while", "return");

    private static final String SYMBOLS = "{}()[].,;+-*/&|<>=~";

    private static class Token {
        final TokenType type;
        final String value;

        Token(TokenType type, String value) {
            this.type = type;
            this.value = value;
        }
    }

    private final List<Token> tokens;
    private int currentIndex = -1;

    public JackTokenizer(Path source) throws IOException {
        String text = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
        this.tokens = tokenize(stripComments(text));
    }

    public boolean hasMoreTokens() {
        return currentIndex + 1 < tokens.size();
    }

    public boolean hasCurrent() {
        return currentIndex >= 0 && currentIndex < tokens.size();
    }

    public void advance() {
        if (currentIndex < tokens.size()) {
            currentIndex++;
        }
    }

    public TokenType tokenType() {
        return current().type;
    }

    public TokenType peekTokenType() {
        if (currentIndex + 1 >= tokens.size()) {
            return null;
        }
        return tokens.get(currentIndex + 1).type;
    }

    public String keyWord() {
        require(TokenType.KEYWORD);
        return current().value;
    }

    public char symbol() {
        require(TokenType.SYMBOL);
        return current().value.charAt(0);
    }

    public String identifier() {
        require(TokenType.IDENTIFIER);
        return current().value;
    }

    public int intVal() {
        require(TokenType.INTEGER_CONSTANT);
        return Integer.parseInt(current().value);
    }

    public String stringVal() {
        require(TokenType.STRING_CONSTANT);
        return current().value;
    }

    public String value() {
        return current().value;
    }

    public String peekValue() {
        if (currentIndex + 1 >= tokens.size()) {
            return null;
        }
        return tokens.get(currentIndex + 1).value;
    }

    public String currentXml() {
        Token token = current();
        switch (token.type) {
            case KEYWORD:
                return "<keyword> " + token.value + " </keyword>";
            case SYMBOL:
                return "<symbol> " + escapeXml(token.value) + " </symbol>";
            case IDENTIFIER:
                return "<identifier> " + token.value + " </identifier>";
            case INTEGER_CONSTANT:
                return "<integerConstant> " + token.value + " </integerConstant>";
            case STRING_CONSTANT:
                return "<stringConstant> " + escapeXml(token.value) + " </stringConstant>";
            default:
                throw new IllegalStateException("Unknown token type: " + token.type);
        }
    }

    private Token current() {
        if (currentIndex < 0 || currentIndex >= tokens.size()) {
            throw new IllegalStateException("No current token");
        }
        return tokens.get(currentIndex);
    }

    private void require(TokenType expected) {
        if (tokenType() != expected) {
            throw new IllegalStateException("Expected " + expected + " but found " + tokenType());
        }
    }

    private static String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static List<Token> tokenize(String source) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (SYMBOLS.indexOf(c) >= 0) {
                tokens.add(new Token(TokenType.SYMBOL, String.valueOf(c)));
                i++;
                continue;
            }
            if (c == '"') {
                int end = source.indexOf('"', i + 1);
                if (end < 0) {
                    throw new IllegalArgumentException("Unterminated string constant");
                }
                tokens.add(new Token(TokenType.STRING_CONSTANT, source.substring(i + 1, end)));
                i = end + 1;
                continue;
            }
            if (isDigit(c)) {
                int start = i;
                while (i < source.length() && isDigit(source.charAt(i))) {
                    i++;
                }
                tokens.add(new Token(TokenType.INTEGER_CONSTANT, source.substring(start, i)));
                continue;
            }
            if (isLetter(c)) {
                int start = i;
                while (i < source.length() && isLetterOrDigit(source.charAt(i))) {
                    i++;
                }
                String word = source.substring(start, i);
                TokenType type = KEYWORDS.contains(word) ? TokenType.KEYWORD : TokenType.IDENTIFIER;
                tokens.add(new Token(type, word));
                continue;
            }
            throw new IllegalArgumentException("Unexpected character: " + c);
        }
        return tokens;
    }

    private static String stripComments(String source) {
        StringBuilder cleaned = new StringBuilder();
        int i = 0;
        boolean inString = false;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (inString) {
                cleaned.append(c);
                if (c == '"') {
                    inString = false;
                }
                i++;
                continue;
            }
            if (c == '"') {
                inString = true;
                cleaned.append(c);
                i++;
                continue;
            }
            if (c == '/' && i + 1 < source.length() && source.charAt(i + 1) == '/') {
                i += 2;
                while (i < source.length() && source.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (c == '/' && i + 1 < source.length() && source.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < source.length()
                        && !(source.charAt(i) == '*' && source.charAt(i + 1) == '/')) {
                    i++;
                }
                if (i + 1 < source.length()) {
                    i += 2;
                } else {
                    i = source.length();
                }
                continue;
            }
            cleaned.append(c);
            i++;
        }
        return cleaned.toString();
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }

    private static boolean isLetterOrDigit(char c) {
        return isLetter(c) || isDigit(c);
    }
}
