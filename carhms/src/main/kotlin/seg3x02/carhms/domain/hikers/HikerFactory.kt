package seg3x02.carhms.domain.hikers

interface HikerFactory {
    fun createHiker(
        email: EmailAddress,
        name: PersonName,
        phone: PhoneNumber,
        homeAddress: HomeAddress,
        dateOfBirth: DateOfBirth,
        emergencyContact: EmergencyContact,
        skillLevel: Difficulty,
        waiver: WaiverAcceptance,
    ): Hiker
}
