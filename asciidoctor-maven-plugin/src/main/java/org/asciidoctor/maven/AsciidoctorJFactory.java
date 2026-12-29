package org.asciidoctor.maven;

import javax.inject.Singleton;
import java.io.File;

import org.apache.maven.plugin.MojoExecutionException;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.jruby.AsciidoctorJRuby;
import org.asciidoctor.jruby.internal.JRubyRuntimeContext;
import org.jruby.Ruby;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates an {@link Asciidoctor} instance taking into consideration the project's
 * GEMs configuration.
 *
 * @author abelsromero
 * @since 3.1.1
 */
@Singleton
public class AsciidoctorJFactory {

    private static final Logger logger = LoggerFactory.getLogger(AsciidoctorJFactory.class);

    Asciidoctor create(String gemPath) throws MojoExecutionException {
        Asciidoctor asciidoctor;
        // Synchronize to prevent concurrent ServiceLoader access during Asciidoctor instance creation
        // This addresses issue #821: race condition in ServiceLoader when multiple threads create instances
        synchronized (AsciidoctorJFactory.class) {
            if (gemPath == null) {
                asciidoctor = AsciidoctorJRuby.Factory.create();
            } else {
                // Replace Windows path separator to avoid paths with mixed \ and /.
                // This happens for instance when setting: <gemPath>${project.build.directory}/gems-provided</gemPath>
                // because the project's path is converted to string.
                String normalizedGemPath = (File.separatorChar == '\\') ? gemPath.replaceAll("\\\\", "/") : gemPath;
                asciidoctor = AsciidoctorJRuby.Factory.create(normalizedGemPath);
            }
        }

        Ruby rubyInstance = null;
        try {
            rubyInstance = (Ruby) JRubyRuntimeContext.class.getMethod("get")
                .invoke(null);
        } catch (NoSuchMethodException e) {
            if (rubyInstance == null) {
                try {
                    rubyInstance = (Ruby) JRubyRuntimeContext.class.getMethod("get", Asciidoctor.class).invoke(null, asciidoctor);
                } catch (Exception e1) {
                    throw new MojoExecutionException("Failed to invoke get(AsciiDoctor) for JRubyRuntimeContext", e1);
                }

            }
        } catch (Exception e) {
            throw new MojoExecutionException("Failed to invoke get for JRubyRuntimeContext", e);
        }

        String gemHome = rubyInstance.evalScriptlet("ENV['GEM_HOME']").toString();
        String gemHomeExpected = (gemPath == null || "".equals(gemPath)) ? "" : gemPath.split(java.io.File.pathSeparator)[0];

        if (!"".equals(gemHome) && !gemHomeExpected.equals(gemHome)) {
            logger.warn("Using inherited external environment to resolve gems ({}), i.e. build is platform dependent!", gemHome);
        }

        return asciidoctor;
    }
}
