package seg3x02.carhms.application.services

// Ports extracted from the existing Cucumber test doubles.
fun interface AdministratorService {
    fun isAdmin(email: String): Boolean
}
