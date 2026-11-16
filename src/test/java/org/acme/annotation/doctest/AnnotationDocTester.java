package org.acme.annotation.doctest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.annotation.Documented;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Base class for annotation documentation tests.
 *
 * <p>Adapted from the doctester pattern for annotation testing. Generates HTML documentation
 * alongside test execution using the "say" idiom.
 *
 * <h2>Usage</h2>
 *
 * <pre>{@code
 * class OtpAnnotationDocTest extends AnnotationDocTester {
 *     @Test
 *     void documentOtpPrimitive() {
 *         sayNextSection("OtpPrimitive Annotation");
 *         say("The OtpPrimitive annotation marks OTP process types...");
 *         sayAndAssertThat("OtpPrimitive has RUNTIME retention",
 *             hasRuntimeRetention(OtpPrimitive.class));
 *     }
 * }
 * }</pre>
 */
public abstract class AnnotationDocTester {

    private final List<DocSection> sections = new ArrayList<>();
    private String currentSection = "Introduction";
    private final List<DocElement> currentContent = new ArrayList<>();
    private final String testName;

    protected AnnotationDocTester() {
        this.testName = this.getClass().getSimpleName();
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // DOCUMENTATION BUILDERS
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Start a new documentation section with a headline.
     *
     * @param title the section title
     */
    protected void sayNextSection(String title) {
        // Flush current content to sections
        if (!currentContent.isEmpty()) {
            sections.add(new DocSection(currentSection, new ArrayList<>(currentContent)));
            currentContent.clear();
        }
        currentSection = title;
    }

    /**
     * Add a paragraph of documentation text.
     *
     * @param text the paragraph text
     */
    protected void say(String text) {
        currentContent.add(new DocParagraph(text));
    }

    /**
     * Add raw HTML to the documentation.
     *
     * @param html the raw HTML
     */
    protected void sayRaw(String html) {
        currentContent.add(new DocRawHtml(html));
    }

    /**
     * Add a code block to the documentation.
     *
     * @param code the code content
     * @param language the language for syntax highlighting
     */
    protected void sayCode(String code, String language) {
        currentContent.add(new DocCodeBlock(code, language));
    }

    /**
     * Assert and document the result as a green success box.
     *
     * @param message the assertion message
     * @param condition the condition to assert
     */
    protected void sayAndAssertThat(String message, boolean condition) {
        assertThat(condition).as(message).isTrue();
        currentContent.add(new DocAssertion(message, true));
    }

    /**
     * Assert and document an equality check.
     *
     * @param message the assertion message
     * @param actual the actual value
     * @param expected the expected value
     */
    protected <T> void sayAndAssertThat(String message, T actual, T expected) {
        assertThat(actual).as(message).isEqualTo(expected);
        currentContent.add(new DocAssertion(message + " (expected: " + expected + ")", true));
    }

    /**
     * Document an annotation with its attributes.
     *
     * @param annotationClass the annotation class to document
     */
    protected void sayAnnotation(Class<? extends Annotation> annotationClass) {
        currentContent.add(new DocAnnotationInfo(annotationClass));
    }

    /**
     * Document an enum with its values.
     *
     * @param enumClass the enum class to document
     */
    protected void sayEnum(Class<? extends Enum<?>> enumClass) {
        currentContent.add(new DocEnumInfo(enumClass));
    }

    /**
     * Add a table to the documentation.
     *
     * @param headers the table headers
     * @param rows the table rows
     */
    protected void sayTable(String[] headers, String[][] rows) {
        currentContent.add(new DocTable(headers, rows));
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // ANNOTATION TEST HELPERS
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Check if an annotation has RUNTIME retention.
     */
    protected boolean hasRuntimeRetention(Class<? extends Annotation> annotationClass) {
        Retention retention = annotationClass.getAnnotation(Retention.class);
        return retention != null
                && retention.value() == java.lang.annotation.RetentionPolicy.RUNTIME;
    }

    /**
     * Check if an annotation is documented.
     */
    protected boolean isDocumented(Class<? extends Annotation> annotationClass) {
        return annotationClass.isAnnotationPresent(Documented.class);
    }

    /**
     * Check if an annotation targets a specific element type.
     */
    protected boolean targetsElementType(
            Class<? extends Annotation> annotationClass, java.lang.annotation.ElementType elementType) {
        Target target = annotationClass.getAnnotation(Target.class);
        if (target == null) return false;
        return Arrays.asList(target.value()).contains(elementType);
    }

    /**
     * Check if an annotation is repeatable.
     */
    protected boolean isRepeatable(Class<? extends Annotation> annotationClass) {
        return annotationClass.isAnnotationPresent(Repeatable.class);
    }

    /**
     * Get the default value of an annotation method.
     */
    protected Object getDefaultValue(Class<? extends Annotation> annotationClass, String methodName) {
        try {
            Method method = annotationClass.getMethod(methodName);
            return method.getDefaultValue();
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // DOCUMENT GENERATION
    // ═══════════════════════════════════════════════════════════════════════════════

    /**
     * Generate the HTML documentation. Call this after all test methods.
     */
    protected void generateDocumentation() {
        // Flush remaining content
        if (!currentContent.isEmpty()) {
            sections.add(new DocSection(currentSection, new ArrayList<>(currentContent)));
        }

        try {
            Path outputDir = Paths.get("target/site/doctester");
            Files.createDirectories(outputDir);

            String html = renderHtml();
            Path outputFile = outputDir.resolve(testName + ".html");
            Files.writeString(outputFile, html);

            // Also update index
            updateIndex(outputDir);

            System.out.println("Documentation generated: " + outputFile.toAbsolutePath());
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate documentation", e);
        }
    }

    private String renderHtml() {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html lang=\"en\">\n");
        sb.append("<head>\n");
        sb.append("  <meta charset=\"UTF-8\">\n");
        sb.append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        sb.append("  <title>").append(testName).append(" - Annotation Documentation</title>\n");
        sb.append("  <link href=\"https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css\" rel=\"stylesheet\">\n");
        sb.append("  <link href=\"https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/themes/prism-tomorrow.min.css\" rel=\"stylesheet\">\n");
        sb.append("  <style>\n");
        sb.append("    body { padding: 20px 0; }\n");
        sb.append("    .doc-section { margin-bottom: 40px; }\n");
        sb.append("    .doc-paragraph { margin-bottom: 15px; }\n");
        sb.append("    .doc-assertion { padding: 10px 15px; border-radius: 4px; margin: 10px 0; }\n");
        sb.append("    .doc-assertion-success { background-color: #d4edda; border-left: 4px solid #28a745; }\n");
        sb.append("    .doc-assertion-failure { background-color: #f8d7da; border-left: 4px solid #dc3545; }\n");
        sb.append("    .doc-code { background: #2d2d2d; border-radius: 4px; padding: 15px; margin: 10px 0; }\n");
        sb.append("    .doc-code code { color: #ccc; }\n");
        sb.append("    .doc-annotation { background: #f8f9fa; border: 1px solid #dee2e6; border-radius: 4px; padding: 15px; margin: 10px 0; }\n");
        sb.append("    .doc-enum { background: #fff3cd; border: 1px solid #ffc107; border-radius: 4px; padding: 15px; margin: 10px 0; }\n");
        sb.append("    .doc-table { margin: 15px 0; }\n");
        sb.append("  </style>\n");
        sb.append("</head>\n");
        sb.append("<body>\n");
        sb.append("  <div class=\"container\">\n");
        sb.append("    <nav class=\"navbar navbar-light bg-light mb-4\">\n");
        sb.append("      <div class=\"container-fluid\">\n");
        sb.append("        <a class=\"navbar-brand\" href=\"index.html\">").append(testName).append("</a>\n");
        sb.append("        <span class=\"navbar-text\">Generated: ")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .append("</span>\n");
        sb.append("      </div>\n");
        sb.append("    </nav>\n");

        for (DocSection section : sections) {
            sb.append("    <div class=\"doc-section\">\n");
            sb.append("      <h1>").append(escapeHtml(section.title)).append("</h1>\n");
            for (DocElement element : section.content) {
                sb.append(element.toHtml());
            }
            sb.append("    </div>\n");
        }

        sb.append("  </div>\n");
        sb.append("  <script src=\"https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/prism.min.js\"></script>\n");
        sb.append("  <script src=\"https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/components/prism-java.min.js\"></script>\n");
        sb.append("</body>\n");
        sb.append("</html>\n");

        return sb.toString();
    }

    private void updateIndex(Path outputDir) throws IOException {
        Path indexFile = outputDir.resolve("index.html");
        StringBuilder sb = new StringBuilder();

        sb.append("<!DOCTYPE html>\n");
        sb.append("<html lang=\"en\">\n");
        sb.append("<head>\n");
        sb.append("  <meta charset=\"UTF-8\">\n");
        sb.append("  <title>Annotation Documentation Index</title>\n");
        sb.append("  <link href=\"https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css\" rel=\"stylesheet\">\n");
        sb.append("</head>\n");
        sb.append("<body>\n");
        sb.append("  <div class=\"container mt-4\">\n");
        sb.append("    <h1>Annotation Documentation</h1>\n");
        sb.append("    <ul class=\"list-group mt-3\">\n");

        Files.list(outputDir)
                .filter(p -> p.toString().endsWith(".html"))
                .filter(p -> !p.getFileName().toString().equals("index.html"))
                .sorted()
                .forEach(p -> {
                    String name = p.getFileName().toString().replace(".html", "");
                    sb.append("      <li class=\"list-group-item\"><a href=\"")
                            .append(p.getFileName())
                            .append("\">")
                            .append(name)
                            .append("</a></li>\n");
                });

        sb.append("    </ul>\n");
        sb.append("  </div>\n");
        sb.append("</body>\n");
        sb.append("</html>\n");

        Files.writeString(indexFile, sb.toString());
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ═══════════════════════════════════════════════════════════════════════════════
    // INTERNAL CLASSES
    // ═══════════════════════════════════════════════════════════════════════════════

    private record DocSection(String title, List<DocElement> content) {}

    private interface DocElement {
        String toHtml();
    }

    private record DocParagraph(String text) implements DocElement {
        @Override
        public String toHtml() {
            return "      <p class=\"doc-paragraph\">" + escapeHtml(text) + "</p>\n";
        }
    }

    private record DocRawHtml(String html) implements DocElement {
        @Override
        public String toHtml() {
            return html;
        }
    }

    private record DocCodeBlock(String code, String language) implements DocElement {
        @Override
        public String toHtml() {
            return "      <div class=\"doc-code\"><pre><code class=\"language-"
                    + language + "\">" + escapeHtml(code) + "</code></pre></div>\n";
        }
    }

    private record DocAssertion(String message, boolean success) implements DocElement {
        @Override
        public String toHtml() {
            String cssClass = success ? "doc-assertion-success" : "doc-assertion-failure";
            String icon = success ? "✓" : "✗";
            return "      <div class=\"doc-assertion " + cssClass + "\"><strong>" + icon + "</strong> "
                    + escapeHtml(message) + "</div>\n";
        }
    }

    private record DocAnnotationInfo(Class<? extends Annotation> annotationClass) implements DocElement {
        @Override
        public String toHtml() {
            StringBuilder sb = new StringBuilder();
            sb.append("      <div class=\"doc-annotation\">\n");
            sb.append("        <h4>@").append(annotationClass.getSimpleName()).append("</h4>\n");
            sb.append("        <p><strong>Package:</strong> ")
                    .append(annotationClass.getPackageName())
                    .append("</p>\n");

            // Retention
            Retention retention = annotationClass.getAnnotation(Retention.class);
            sb.append("        <p><strong>Retention:</strong> ")
                    .append(retention != null ? retention.value() : "CLASS (default)")
                    .append("</p>\n");

            // Target
            Target target = annotationClass.getAnnotation(Target.class);
            sb.append("        <p><strong>Target:</strong> ");
            if (target != null) {
                sb.append(Arrays.toString(target.value()));
            } else {
                sb.append("All element types");
            }
            sb.append("</p>\n");

            // Documented
            sb.append("        <p><strong>Documented:</strong> ")
                    .append(annotationClass.isAnnotationPresent(Documented.class))
                    .append("</p>\n");

            // Methods/attributes
            sb.append("        <h5>Attributes:</h5>\n");
            sb.append("        <ul>\n");
            for (Method method : annotationClass.getDeclaredMethods()) {
                sb.append("          <li><code>").append(method.getName()).append("</code>");
                sb.append(": ").append(method.getReturnType().getSimpleName());
                Object defaultValue = method.getDefaultValue();
                if (defaultValue != null) {
                    sb.append(" (default: ").append(formatDefaultValue(defaultValue)).append(")");
                }
                sb.append("</li>\n");
            }
            sb.append("        </ul>\n");
            sb.append("      </div>\n");
            return sb.toString();
        }

        private String formatDefaultValue(Object value) {
            if (value instanceof String && ((String) value).isEmpty()) return "\"\"";
            if (value instanceof Object[] arr) return Arrays.toString(arr);
            if (value instanceof Class<?> cl) return cl.getSimpleName() + ".class";
            return String.valueOf(value);
        }
    }

    private record DocEnumInfo(Class<? extends Enum<?>> enumClass) implements DocElement {
        @Override
        public String toHtml() {
            StringBuilder sb = new StringBuilder();
            sb.append("      <div class=\"doc-enum\">\n");
            sb.append("        <h4>").append(enumClass.getSimpleName()).append("</h4>\n");
            sb.append("        <p><strong>Values (").append(enumClass.getEnumConstants().length)
                    .append("):</strong></p>\n");
            sb.append("        <ul>\n");
            for (Enum<?> constant : enumClass.getEnumConstants()) {
                sb.append("          <li><code>").append(constant.name()).append("</code></li>\n");
            }
            sb.append("        </ul>\n");
            sb.append("      </div>\n");
            return sb.toString();
        }
    }

    private record DocTable(String[] headers, String[][] rows) implements DocElement {
        @Override
        public String toHtml() {
            StringBuilder sb = new StringBuilder();
            sb.append("      <table class=\"table table-striped doc-table\">\n");
            sb.append("        <thead><tr>\n");
            for (String header : headers) {
                sb.append("          <th>").append(escapeHtml(header)).append("</th>\n");
            }
            sb.append("        </tr></thead>\n");
            sb.append("        <tbody>\n");
            for (String[] row : rows) {
                sb.append("          <tr>\n");
                for (String cell : row) {
                    sb.append("            <td>").append(escapeHtml(cell)).append("</td>\n");
                }
                sb.append("          </tr>\n");
            }
            sb.append("        </tbody>\n");
            sb.append("      </table>\n");
            return sb.toString();
        }
    }
}
