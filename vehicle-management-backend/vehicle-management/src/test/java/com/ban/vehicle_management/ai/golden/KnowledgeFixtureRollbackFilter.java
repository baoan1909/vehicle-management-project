package com.ban.vehicle_management.ai.golden;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

/** Only installed in the disposable socket test. Controller/use-case authorization stays real.
 * The servlet thread owns the transaction, so REQUIRED business writes join and roll back. */
final class KnowledgeFixtureRollbackFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Knowledge-Fixture-Rollback";
    private final TransactionTemplate transaction;
    KnowledgeFixtureRollbackFilter(PlatformTransactionManager manager) { transaction=new TransactionTemplate(manager); }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"true".equals(request.getHeader(HEADER));
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        String path=request.getRequestURI();
        if(!(path.contains("/api/notifications/") || path.matches(".*/api/parking/parking-lots/[^/]+/reviews/me")))
            throw new ServletException("Fixture rollback path is not allowed");
        try {
            transaction.executeWithoutResult(status -> {
                try { chain.doFilter(request,response); }
                catch(IOException|ServletException failure) { throw new FixtureRequestFailure(failure); }
                finally { status.setRollbackOnly(); }
            });
        } catch(FixtureRequestFailure failure) {
            if(failure.getCause() instanceof IOException io)throw io;
            throw (ServletException)failure.getCause();
        }
    }
    private static final class FixtureRequestFailure extends RuntimeException {
        FixtureRequestFailure(Exception cause) { super(cause); }
    }
}
