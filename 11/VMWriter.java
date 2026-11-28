import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class VMWriter implements Closeable {
    private static final Set<String> SEGMENTS = new HashSet<>(Arrays.asList(
            "constant", "local", "argument", "this", "that", "static", "pointer", "temp"));
    private static final Set<String> ARITHMETIC = new HashSet<>(Arrays.asList(
            "add", "sub", "neg", "eq", "gt", "lt", "and", "or", "not"));

    private final BufferedWriter writer;

    public VMWriter(Path target) throws IOException {
        this.writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8);
    }

    public void writePush(String segment, int index) throws IOException {
        requireSegment(segment);
        requireNonNegative(index);
        write("push " + segment + " " + index);
    }

    public void writePop(String segment, int index) throws IOException {
        requireSegment(segment);
        requireNonNegative(index);
        write("pop " + segment + " " + index);
    }

    public void writeArithmetic(String command) throws IOException {
        if (!ARITHMETIC.contains(command)) {
            throw new IllegalArgumentException("Unsupported arithmetic command: " + command);
        }
        write(command);
    }

    public void writeLabel(String label) throws IOException {
        write("label " + label);
    }

    public void writeGoto(String label) throws IOException {
        write("goto " + label);
    }

    public void writeIf(String label) throws IOException {
        write("if-goto " + label);
    }

    public void writeCall(String name, int nArgs) throws IOException {
        requireNonNegative(nArgs);
        write("call " + name + " " + nArgs);
    }

    public void writeFunction(String name, int nLocals) throws IOException {
        requireNonNegative(nLocals);
        write("function " + name + " " + nLocals);
    }

    public void writeReturn() throws IOException {
        write("return");
    }

    @Override
    public void close() throws IOException {
        writer.close();
    }

    private void write(String line) throws IOException {
        writer.write(line);
        writer.newLine();
    }

    private static void requireSegment(String segment) {
        if (!SEGMENTS.contains(segment)) {
            throw new IllegalArgumentException("Unsupported segment: " + segment);
        }
    }

    private static void requireNonNegative(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("Value must be non-negative: " + value);
        }
    }
}
