package com.gymmanagement.api.shared.websocket;

import com.gymmanagement.api.auth.repository.AppUserRepository;
import com.gymmanagement.api.shared.security.InvalidTokenException;
import com.gymmanagement.api.shared.security.JwtService;
import io.jsonwebtoken.JwtException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {
    private static final Logger log = LoggerFactory.getLogger(StompAuthChannelInterceptor.class);

    private final JwtService jwtService;
    private final AppUserRepository userRepository;

    public StompAuthChannelInterceptor(JwtService jwtService, AppUserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT.equals(command) || StompCommand.STOMP.equals(command)) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null) {
                header = accessor.getFirstNativeHeader("authorization");
            }
            if (header == null || !header.startsWith("Bearer ")) {
                log.warn("[WS] Từ chối STOMP CONNECT do thiếu Authorization Bearer token");
                throw new MessagingException("Thiếu access token");
            }
            try {
                var claims = jwtService.parseAndValidate(header.substring(7), JwtService.ACCESS_TOKEN);
                var user = userRepository.findById(jwtService.getUserId(claims))
                        .filter(acc -> acc.isEnabled() && !acc.isLocked())
                        .filter(acc -> acc.getCredentialVersion() == jwtService.getCredentialVersion(claims))
                        .orElseThrow(() -> new MessagingException("Tài khoản không hợp lệ"));
                accessor.setUser(new UsernamePasswordAuthenticationToken(
                        user.getId().toString(),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
                log.info("[WS] STOMP kết nối thành công cho accountId={} (role={})",
                        user.getId(), user.getRole());
            } catch (JwtException | InvalidTokenException ex) {
                log.warn("[WS] Từ chối STOMP CONNECT do token không hợp lệ: {}", ex.getMessage());
                throw new MessagingException("Token không hợp lệ hoặc đã hết hạn");
            }
        }

        if (StompCommand.SUBSCRIBE.equals(command)) {
            String destination = accessor.getDestination();
            if (accessor.getUser() == null
                    || destination == null
                    || !destination.startsWith("/user/queue/")) {
                log.warn("[WS] Từ chối SUBSCRIBE destination={} user={}",
                        destination, accessor.getUser());
                throw new MessagingException("Không được phép đăng ký kênh này");
            }
            log.info("[WS] Đã đăng ký kênh {} cho accountId={}",
                    destination, accessor.getUser().getName());
        }
        return message;
    }
}
