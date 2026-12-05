package seg3x02.carhms.domain.hikers

import java.util.UUID

class StubHikerFactory : HikerFactory {
    override fun createHiker(
        email: EmailAddress,
        name: PersonName,
        phone: PhoneNumber,
        homeAddress: HomeAddress,
        dateOfBirth: DateOfBirth,
        emergencyContact: EmergencyContact,
        skillLevel: Difficulty,
        waiver: WaiverAcceptance,
    ): Hiker = Hiker(
        id = HikerId(UUID.randomUUID().toString()),
        email = email,
        name = name,
        phone = phone,
        homeAddress = homeAddress,
        dateOfBirth = dateOfBirth,
        emergencyContact = emergencyContact,
        skillLevel = skillLevel,
        waiver = waiver,
    )
}
