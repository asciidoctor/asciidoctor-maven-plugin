/**
 * Handles the messages that Asciidoctor writes to its log during a conversion.
 * <p>
 * It captures and formats the log records, and finds the records that must cause the build
 * to fail. It also contains the classes that Maven maps to the {@code logHandler}
 * configuration.
 */
package org.asciidoctor.maven.log;
