package vn.vongmoi.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Resolve external data consistently when launched from the root, backend or an IDE. */
public final class ProjectPaths {
    private static final Path ROOT = findRoot();

    private ProjectPaths() {}

    public static Path resolve(String path) {
        return ROOT.resolve(path).toAbsolutePath().normalize();
    }

    private static Path findRoot() {
        String configured = System.getenv("VONGMOI_HOME");
        if (configured != null && !configured.trim().isEmpty()) {
            return Paths.get(configured).toAbsolutePath().normalize();
        }
        Path workingDirectory = Paths.get("").toAbsolutePath().normalize();
        for (Path candidate = workingDirectory; candidate != null; candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("backend/pom.xml"))
                    && Files.isDirectory(candidate.resolve("database"))) {
                return candidate;
            }
        }
        // A deployed JAR uses its working directory, or the explicit VONGMOI_HOME.
        return workingDirectory;
    }
}
