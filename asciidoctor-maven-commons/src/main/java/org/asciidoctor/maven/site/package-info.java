/**
 * Contains the logic that the modules for maven-site-plugin share.
 * <p>
 * It reads the Asciidoctor configuration from the configuration of maven-site-plugin,
 * finds the base directory of the site, and sends the document header metadata to Doxia.
 * This package does not parse documents. Each Doxia module supplies its own parser.
 */
package org.asciidoctor.maven.site;
