package edu.io;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Pattern;

public class Main {
    private static FileSystemComponent root;

    public static void main(String[] args) throws IOException {
        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                displayMenu();
                System.out.print("Wybierz opcję: ");
                String choice = scanner.nextLine();
                
                switch (choice) {
                    case "1" -> scanDirectory(scanner);
                    case "2" -> displayTree();
                    case "3" -> countFilesByType();
                    case "4" -> countLinesByType(scanner);
                    case "0" -> {
                        running = false;
                        System.out.println("Do zobaczenia!");
                    }
                    default -> System.out.println("Nieprawidłowa opcja!");
                }
            }
        }
    }
    
    private static void displayMenu() {
        System.out.println("MENU:");
        System.out.println("1. Skanowanie zawartości wskazanego katalogu");
        System.out.println("2. Wyświetlanie drzewa");
        System.out.println("3. Zliczanie plików poszczególnych typów");
        System.out.println("4. Zliczanie liczby wierszy w plikach");
        System.out.println("0. Wyjście");
    }
    
    private static void scanDirectory(Scanner scanner) throws IOException {
        System.out.print("Podaj ścieżkę katalogu: ");
        String pathStr = scanner.nextLine();
        
        Path path = Paths.get(pathStr);
        if (!Files.exists(path) || !Files.isDirectory(path)) {
            System.out.println("Katalog nie istnieje!");
            return;
        }
        
        root = FileSystemScanner.scanDirectory(path);
        System.out.println("Katalog został zeskanowany");
    }
    
    private static void displayTree() {
        if (root == null) {
            System.out.println("Najpierw zeskanuj katalog!");
            return;
        }
        System.out.println("\nStruktura drzewa:");
        System.out.println(root.display(0));
    }
    
    private static void countFilesByType() {
        if (root == null) {
            System.out.println("Najpierw zeskanuj katalog!");
            return;
        }
        
        FileCounterVisitor visitor = new FileCounterVisitor();
        root.accept(visitor);
        
        System.out.println("\nPliki według typu:");
        System.out.println("Java source files: " + visitor.getJavaFiles().size());
        System.out.println("Text files: " + visitor.getTextFiles().size());
        System.out.println("Gradle files: " + visitor.getGradleFiles().size());
        System.out.println("Other files: " + visitor.getOtherFiles().size());
    }
    
    private static void countLinesByType(Scanner scanner) {
        if (root == null) {
            System.out.println("Najpierw zeskanuj katalog!");
            return;
        }
        
        System.out.println("\nDostępne typy:");
        System.out.println("1. Java source files");
        System.out.println("2. Text files");
        System.out.println("3. Gradle files");
        System.out.print("Wybierz typ: ");
        String typeChoice = scanner.nextLine();
        
        String fileType = switch (typeChoice) {
            case "1" -> "java";
            case "2" -> "text";
            case "3" -> "gradle";
            default -> {
                System.out.println("Nieprawidłowy wybór!");
                yield null;
            }
        };
        
        if (fileType == null) return;
        
        LineCounterVisitor visitor = new LineCounterVisitor(fileType);
        root.accept(visitor);
        
        System.out.println("Liczba linii w " + fileType + " files: " + visitor.getTotalLines());
    }
}

interface FileSystemComponent {
    String getName();
    void accept(Visitor visitor);
    String display(int depth);
    boolean isDirectory();
    Path getPath();
}

class FileComponent implements FileSystemComponent {
    private final String name;
    private final Path path;
    
    public FileComponent(String name, Path path) {
        this.name = name;
        this.path = path;
    }
    
    @Override
    public String getName() {
        return name;
    }
    
    @Override
    public Path getPath() {
        return path;
    }
    
    @Override
    public void accept(Visitor visitor) {
        visitor.visit(this);
    }
    
    @Override
    public String display(int depth) {
        return "    ".repeat(depth) + name;
    }
    
    @Override
    public boolean isDirectory() {
        return false;
    }
}

class DirectoryComponent implements FileSystemComponent {
    private final String name;
    private final Path path;
    private final List<FileSystemComponent> children;
    
    public DirectoryComponent(String name, Path path) {
        this.name = name;
        this.path = path;
        this.children = new ArrayList<>();
    }
    
    public void addComponent(FileSystemComponent component) {
        children.add(component);
    }
    
    public List<FileSystemComponent> getChildren() {
        return children;
    }
    
    @Override
    public String getName() {
        return name;
    }
    
    @Override
    public Path getPath() {
        return path;
    }
    
    @Override
    public void accept(Visitor visitor) {
        visitor.visit(this);
        for (FileSystemComponent child : children) {
            child.accept(visitor);
        }
    }
    
    @Override
    public String display(int depth) {
        StringBuilder sb = new StringBuilder();
        sb.append("    ".repeat(depth)).append(name).append("/\n");
        for (FileSystemComponent child : children) {
            sb.append(child.display(depth + 1)).append("\n");
        }
        return sb.toString();
    }
    
    @Override
    public boolean isDirectory() {
        return true;
    }
}

interface Visitor {
    void visit(FileComponent file);
    void visit(DirectoryComponent directory);
}

class FileSystemScanner {
    public static FileSystemComponent scanDirectory(Path path) throws IOException {
        String dirName = path.getFileName() != null ? path.getFileName().toString() : path.toString();
        DirectoryComponent directory = new DirectoryComponent(dirName, path);
        
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(path)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry)) {
                    FileSystemComponent subDir = scanDirectory(entry);
                    directory.addComponent(subDir);
                } else {
                    String fileName = entry.getFileName().toString();
                    directory.addComponent(new FileComponent(fileName, entry));
                }
            }
        }
        return directory;
    }
}

class FileCounterVisitor implements Visitor {
    private final List<FileComponent> javaFiles = new ArrayList<>();
    private final List<FileComponent> textFiles = new ArrayList<>();
    private final List<FileComponent> gradleFiles = new ArrayList<>();
    private final List<FileComponent> otherFiles = new ArrayList<>();
    
    private final Pattern javaPattern = Pattern.compile(".+\\.java$");
    private final Pattern textPattern = Pattern.compile(".+\\.(txt|md)$");
    private final Pattern gradlePattern = Pattern.compile(".+\\.(gradle|kts)$");
    
    @Override
    public void visit(FileComponent file) {
        String name = file.getName().toLowerCase();
        
        if (javaPattern.matcher(name).matches()) {
            javaFiles.add(file);
        } else if (textPattern.matcher(name).matches()) {
            textFiles.add(file);
        } else if (gradlePattern.matcher(name).matches()) {
            gradleFiles.add(file);
        } else {
            otherFiles.add(file);
        }
    }
    
    @Override
    public void visit(DirectoryComponent directory) {
    }
    
    public List<FileComponent> getJavaFiles() { return javaFiles; }
    public List<FileComponent> getTextFiles() { return textFiles; }
    public List<FileComponent> getGradleFiles() { return gradleFiles; }
    public List<FileComponent> getOtherFiles() { return otherFiles; }
}

class LineCounterVisitor implements Visitor {
    private final String targetType;
    private int totalLines = 0;
    
    private final Pattern javaPattern = Pattern.compile(".+\\.java$");
    private final Pattern textPattern = Pattern.compile(".+\\.(txt|md)$");
    private final Pattern gradlePattern = Pattern.compile(".+\\.(gradle|kts)$");
    
    public LineCounterVisitor(String targetType) {
        this.targetType = targetType;
    }
    
    @Override
    public void visit(FileComponent file) {
        if (matchesType(file.getName())) {
            try {
                long lines = Files.lines(file.getPath()).count();
                totalLines += lines;
            } catch (IOException e) {
                System.out.println("Błąd odczytu pliku: " + file.getPath());
            }
        }
    }
    
    @Override
    public void visit(DirectoryComponent directory) {
    }
    
    private boolean matchesType(String fileName) {
        String name = fileName.toLowerCase();
        return switch (targetType) {
            case "java" -> javaPattern.matcher(name).matches();
            case "text" -> textPattern.matcher(name).matches();
            case "gradle" -> gradlePattern.matcher(name).matches();
            default -> false;
        };
    }
    
    public int getTotalLines() {
        return totalLines;
    }
}