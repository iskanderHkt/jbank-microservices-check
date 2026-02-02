package kg.ademity.transaction_service.transaction.annotation;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Component
@Aspect
@Slf4j
public class ExecutionTimeAspect {

    @Around("@annotation(kg.ademity.transaction_service.transaction.annotation.ExecutionTime)")
    public Object executionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature methodSignature = (MethodSignature) joinPoint.getSignature();
        Method method = methodSignature.getMethod();
        ExecutionTime annotation = method.getAnnotation(ExecutionTime.class);

        String methodName = methodSignature.getDeclaringTypeName() + "." + methodSignature.getName();
        String description = annotation.value().isEmpty() ? methodName : annotation.value();

        long startTime = System.currentTimeMillis();

        try {
            Object result = joinPoint.proceed();
            return result;
        } finally {
            long endTime = System.currentTimeMillis();
            long executionTime = endTime - startTime;

            log.info("[{}] executed in {} ms", description, executionTime);
        }

    }
}
