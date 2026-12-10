package seg3x02.carhms.domain.notifications

interface NotificationService {

    fun send(recipient: String, kind: String, body: String = "")
}
