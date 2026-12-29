package org.asciidoctor.maven.conversion;

import java.util.Map;
import java.util.Properties;

/**
 * Contains the configured values that define the attributes of a conversion.
 *
 * @author abelsromero
 * @since 4.0.0
 */
public record AttributesConfiguration(
    boolean embedAssets,
    Map<String, Object> attributes,
    String attributesChain,
    Properties projectProperties) {
}
