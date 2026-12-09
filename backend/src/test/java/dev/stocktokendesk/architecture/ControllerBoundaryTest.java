package dev.stocktokendesk.architecture;

import java.lang.reflect.Field;
import org.springframework.core.io.Resource;
import org.springframework.core.type.AnnotationMetadata;

import java.io.IOException;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ControllerBoundaryTest {
    @Test void httpControllersDelegateToApplicationServices() throws IOException, ClassNotFoundException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        CachingMetadataReaderFactory metadata = new CachingMetadataReaderFactory(resolver);
        Resource[] classes = resolver.getResources("classpath*:dev/stocktokendesk/**/*.class");
        int controllers = 0;
        for (Resource resource : classes) {
            AnnotationMetadata type = metadata.getMetadataReader(resource).getAnnotationMetadata();
            if (!type.hasAnnotation(RestController.class.getName())) continue;
            controllers++;
            Class<?> controller = Class.forName(type.getClassName(), false, getClass().getClassLoader());
            for (Field field : controller.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) continue;
                assertTrue(Modifier.isFinal(field.getModifiers()) && field.getType().getSimpleName().endsWith("Service"),
                        () -> controller.getSimpleName() + "." + field.getName() + " must be a constructor-injected application service");
            }
        }
        assertTrue(controllers > 0, "Controller boundary check did not discover HTTP controllers");
    }
}
