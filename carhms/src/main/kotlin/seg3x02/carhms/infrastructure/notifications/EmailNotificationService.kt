package seg3x02.carhms.infrastructure.notifications

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Component
import seg3x02.carhms.domain.notifications.NotificationService

@Component
class EmailNotificationService(
    private val mailSender: JavaMailSender,
    @Value("\${carhms.mail.from:}") private val from: String,
    @Value("\${carhms.mail.subject-prefix:[CAR-HMS] }") private val subjectPrefix: String,
) : NotificationService {
    override fun send(recipient: String, kind: String, body: String) {
        check(from.isNotBlank()) {
            "No sender address configured: set carhms.mail.from or MAIL_USERNAME"
        }
        val subject = NotificationSubjects.forKind(kind)
        val message = SimpleMailMessage()
        message.from = from
        message.setTo(recipient)
        message.subject = subjectPrefix + subject
        message.text = body.ifBlank { subject }
        mailSender.send(message)
        logger.info("Sent a {} notification to {}", kind, recipient)
    }

    companion object {
        private val logger = LoggerFactory.getLogger(EmailNotificationService::class.java)
    }
}
