package uz.salikhdev.chat_app.controller;

import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.web.bind.annotation.ControllerAdvice;
import uz.salikhdev.chat_app.dto.response.ErrorResponse;

import java.security.Principal;
import java.time.Instant;

@ControllerAdvice
public class WebSocketExceptionHandler {

    @MessageExceptionHandler(Exception.class)
    @SendToUser("/queue/errors")
    public ErrorResponse handleException(Exception ex, Principal principal) {
        return new ErrorResponse(
                "ERROR",
                ex.getMessage(),
                Instant.now()
        );
    }
}
