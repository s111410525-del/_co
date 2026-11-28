import java.util.HashMap;
import java.util.Map;

public class SymbolTable {
    public enum Kind {
        STATIC, FIELD, ARG, VAR, NONE
    }

    public static class Symbol {
        public final String name;
        public final String type;
        public final Kind kind;
        public final int index;

        Symbol(String name, String type, Kind kind, int index) {
            this.name = name;
            this.type = type;
            this.kind = kind;
            this.index = index;
        }
    }

    private final Map<String, Symbol> symbols = new HashMap<>();
    private final int[] counts = new int[Kind.values().length];

    public void reset() {
        symbols.clear();
        for (int i = 0; i < counts.length; i++) {
            counts[i] = 0;
        }
    }

    public void define(String name, String type, Kind kind) {
        if (kind == Kind.NONE) {
            throw new IllegalArgumentException("Cannot define symbol with kind NONE: " + name);
        }
        Symbol symbol = new Symbol(name, type, kind, counts[kind.ordinal()]);
        counts[kind.ordinal()]++;
        symbols.put(name, symbol);
    }

    public int varCount(Kind kind) {
        return counts[kind.ordinal()];
    }

    public Kind kindOf(String name) {
        Symbol symbol = symbols.get(name);
        return symbol == null ? Kind.NONE : symbol.kind;
    }

    public String typeOf(String name) {
        Symbol symbol = symbols.get(name);
        if (symbol == null) {
            throw new IllegalArgumentException("Undefined symbol: " + name);
        }
        return symbol.type;
    }

    public int indexOf(String name) {
        Symbol symbol = symbols.get(name);
        if (symbol == null) {
            throw new IllegalArgumentException("Undefined symbol: " + name);
        }
        return symbol.index;
    }

    public Symbol resolve(String name) {
        return symbols.get(name);
    }
}
