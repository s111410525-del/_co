import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class TokenizerMain {
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java TokenizerMain <file.jack | directory>");
            System.exit(1);
        }
        try {
            Path input = resolveInput(args[0]);
            if (Files.isDirectory(input)) {
                for (Path file : listJackFiles(input)) {
                    System.out.println("Wrote " + tokenizeFile(file));
                }
            } else {
                System.out.println("Wrote " + tokenizeFile(input));
            }
        } catch (IOException e) {
            System.err.println("I/O error: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            System.err.println("Tokenizing error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static Path tokenizeFile(Path input) throws IOException {
        Path output = outputPath(input);
        JackTokenizer tokenizer = new JackTokenizer(input);
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            writer.write("<tokens>");
            writer.newLine();
            while (tokenizer.hasMoreTokens()) {
                tokenizer.advance();
                writer.write(tokenizer.currentXml());
                writer.newLine();
            }
            writer.write("</tokens>");
            writer.newLine();
        }
        return output;
    }

    private static Path resolveInput(String argument) {
        Path path = Paths.get(argument);
        if (!Files.exists(path) && !argument.toLowerCase().endsWith(".jack")) {
            path = Paths.get(argument + ".jack");
        }
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("Input path not found: " + path);
        }
        return path;
    }

    private static List<Path> listJackFiles(Path directory) throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".jack"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                    .forEach(files::add);
        }
        if (files.isEmpty()) {
            throw new IllegalArgumentException("No .jack files found in directory: " + directory);
        }
        return files;
    }

    private static Path outputPath(Path input) {
        String name = input.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        Path parent = input.getParent();
        return parent == null ? Paths.get(base + "T.xml") : parent.resolve(base + "T.xml");
    }
}
