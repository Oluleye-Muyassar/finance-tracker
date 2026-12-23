package dev.tutorial.finance.ops;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ServiceMetricsAspect {
    private final MeterRegistry registry;

    ServiceMetricsAspect(MeterRegistry registry) {
        this.registry = registry;
    }

    @Around("execution(* dev.tutorial.finance..*Service.*(..))")
    public Object time(ProceedingJoinPoint call) throws Throwable {

        Timer.Sample sample = Timer.start(registry);
        try {

            return call.proceed();
        } finally {

            var operation = call.getSignature().getDeclaringType().getSimpleName()
                + "." + call.getSignature().getName();

            sample.stop(Timer.builder("service.operation.duration")

                .tag("operation", operation)
                .register(registry));
        }
    }
}
