package seg3x02.carhms.infrastructure.web

import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import seg3x02.carhms.application.dtos.queries.CancelHikeQuery
import seg3x02.carhms.application.dtos.queries.CancelSignUpQuery
import seg3x02.carhms.application.dtos.queries.CloseHikeQuery
import seg3x02.carhms.application.dtos.queries.CreateHikeQuery
import seg3x02.carhms.application.dtos.queries.HikeDetailsQuery
import seg3x02.carhms.application.dtos.queries.HikerDetailsQuery
import seg3x02.carhms.application.dtos.queries.HikerSignUpsQuery
import seg3x02.carhms.application.dtos.queries.MatchingHikesQuery
import seg3x02.carhms.application.dtos.queries.RegisterHikerQuery
import seg3x02.carhms.application.dtos.queries.RegisterLeaderCertificationQuery
import seg3x02.carhms.application.dtos.queries.SearchHikesQuery
import seg3x02.carhms.application.dtos.queries.SendHikeReminderQuery
import seg3x02.carhms.application.dtos.queries.SignInQuery
import seg3x02.carhms.application.dtos.queries.SignOutQuery
import seg3x02.carhms.application.dtos.queries.SignUpForHikeQuery
import seg3x02.carhms.application.dtos.queries.TrailByNameQuery
import seg3x02.carhms.application.dtos.queries.TrailUsageReportQuery
import seg3x02.carhms.application.dtos.queries.UpdateHikerInfoQuery
import seg3x02.carhms.application.dtos.queries.UpdateMembershipStatusQuery
import seg3x02.carhms.application.dtos.responses.ReminderDTO
import seg3x02.carhms.application.dtos.responses.toResponse
import seg3x02.carhms.application.services.AdministratorService
import seg3x02.carhms.application.usecases.BrowseHikes
import seg3x02.carhms.application.usecases.BrowseTrails
import seg3x02.carhms.application.usecases.CancelHike
import seg3x02.carhms.application.usecases.CancelSignUp
import seg3x02.carhms.application.usecases.CloseHike
import seg3x02.carhms.application.usecases.CreateHike
import seg3x02.carhms.application.usecases.ManageSession
import seg3x02.carhms.application.usecases.RegisterHiker
import seg3x02.carhms.application.usecases.ReportTrailUsage
import seg3x02.carhms.application.usecases.SendHikeReminder
import seg3x02.carhms.application.usecases.SignUpForHike
import seg3x02.carhms.application.usecases.UpdateHiker
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.node.ObjectNode
import java.security.Principal
import java.util.Locale
import kotlin.reflect.full.primaryConstructor

/** Qui peut invoquer une commande. Le detail des regles reste dans la couche applicative. */
enum class Access { PUBLIC, AUTHENTICATED, SELF_OR_ADMIN, ADMIN }

/**
 * Une commande applicative exposee sur le web. Le type du DTO de requete est
 * efface ici : la conversion est faite une seule fois a l'enregistrement.
 */
class Command internal constructor(
    val name: String,
    val input: Class<*>?,
    val access: Access,
    val actorFields: List<String>,
    val targetField: String?,
    val status: HttpStatus,
    private val action: (Any) -> Any?,
) {
    fun invoke(query: Any): Any? = action(query)
}

data class FieldDTO(val name: String, val type: String, val optional: Boolean)

data class CommandDTO(
    val name: String,
    val access: Access,
    val serverSuppliedFields: List<String>,
    val input: List<FieldDTO>,
)

data class ErrorDTO(val error: String, val message: String?)

internal fun sameEmail(left: String?, right: String?): Boolean =
    left != null && right != null &&
        left.trim().lowercase(Locale.ROOT) == right.trim().lowercase(Locale.ROOT)

/**
 * Catalogue des commandes applicatives, construit une fois au demarrage.
 *
 * Ne depend que d'interfaces de la couche applicative, jamais du domaine ni des
 * depots, conformement a la regle du livrable 3 sur les adaptateurs web.
 */
@Component
@Profile("web")
class CommandCatalog(
    private val browseHikes: BrowseHikes,
    private val browseTrails: BrowseTrails,
    private val cancelHike: CancelHike,
    private val cancelSignUp: CancelSignUp,
    private val closeHike: CloseHike,
    private val createHike: CreateHike,
    private val registerHiker: RegisterHiker,
    private val sendHikeReminder: SendHikeReminder,
    private val signUpForHike: SignUpForHike,
    private val updateHiker: UpdateHiker,
    private val session: ManageSession,
    private val trailUsage: ReportTrailUsage,
    private val administrators: AdministratorService,
) {
    private val commands = LinkedHashMap<String, Command>()

    /**
     * Enregistre une commande. Les arguments optionnels et le `vararg` des
     * champs d'acteur permettent de decrire n'importe laquelle des commandes du
     * systeme sur une seule ligne, quelle que soit la richesse de son DTO.
     *
     * @param actorFields champs du corps JSON ecrases par le courriel de
     *   l'appelant authentifie, afin qu'un client ne puisse jamais se declarer
     *   quelqu'un d'autre.
     * @param targetField champ identifiant le randonneur visee, pour l'acces
     *   SELF_OR_ADMIN.
     */
    private inline fun <reified Q : Any> register(
        name: String,
        access: Access,
        vararg actorFields: String,
        targetField: String? = null,
        status: HttpStatus = HttpStatus.OK,
        noinline action: (Q) -> Any?,
    ) {
        @Suppress("UNCHECKED_CAST")
        commands[name] = Command(
            name = name,
            input = if (Q::class == Unit::class) null else Q::class.java,
            access = access,
            actorFields = actorFields.toList(),
            targetField = targetField,
            status = status,
            action = action as (Any) -> Any?,
        )
    }

    init {
        // --- Parcourir les randonnees et les sentiers (visiteur) --------------
        register<Unit>("listOpenHikes", Access.PUBLIC) { browseHikes.listOpenHikes() }
        register<SearchHikesQuery>("searchHikes", Access.PUBLIC) { browseHikes.searchHikes(it) }
        register<HikeDetailsQuery>("viewHikeDetails", Access.PUBLIC) { browseHikes.viewHikeDetails(it) }
        register<Unit>("getAllTrails", Access.PUBLIC) { browseTrails.getAllTrails() }
        register<TrailByNameQuery>("getTrailByName", Access.PUBLIC) { browseTrails.getTrailByName(it) }

        // --- Enregistrement et session ---------------------------------------
        register<RegisterHikerQuery>("registerHiker", Access.PUBLIC, status = HttpStatus.CREATED) {
            registerHiker.registerHiker(it)
        }
        register<SignInQuery>("signIn", Access.PUBLIC) { session.signIn(it) }
        register<SignOutQuery>("signOut", Access.AUTHENTICATED, "email") { session.signOut(it) }

        // --- Randonneur connecte ---------------------------------------------
        register<MatchingHikesQuery>("listHikesMatchingSkillLevel", Access.AUTHENTICATED, "hikerEmail") {
            browseHikes.listHikesMatchingSkillLevel(it)
        }
        register<SignUpForHikeQuery>(
            "signUpForHike", Access.AUTHENTICATED, "hikerEmail", status = HttpStatus.CREATED,
        ) { signUpForHike.signUpForHike(it) }
        register<HikerSignUpsQuery>("listHikerSignUps", Access.AUTHENTICATED, "hikerEmail") {
            cancelSignUp.listHikerSignUps(it)
        }
        register<CancelSignUpQuery>("cancelSignUp", Access.AUTHENTICATED, "hikerEmail") {
            cancelSignUp.cancelSignUp(it)
        }

        // --- Profil : le randonneur lui-meme ou un administrateur ------------
        register<HikerDetailsQuery>(
            "viewHikerDetails", Access.SELF_OR_ADMIN, "requestedBy", targetField = "hikerEmail",
        ) { updateHiker.viewHikerDetails(it) }
        register<UpdateHikerInfoQuery>(
            "updateHikerInfo", Access.SELF_OR_ADMIN, "requestedBy", targetField = "hikerEmail",
        ) { updateHiker.updateHikerInfo(it) }

        // --- Organisateur -----------------------------------------------------
        register<CreateHikeQuery>(
            "createHike", Access.AUTHENTICATED, "organizerEmail", status = HttpStatus.CREATED,
        ) { createHike.createHike(it) }
        register<CancelHikeQuery>("cancelHike", Access.AUTHENTICATED, "cancelledBy") {
            cancelHike.cancelHike(it)
        }

        // --- Administrateur ---------------------------------------------------
        register<UpdateMembershipStatusQuery>("updateMembershipStatus", Access.ADMIN, "updatedBy") {
            updateHiker.updateMembershipStatus(it)
        }
        register<RegisterLeaderCertificationQuery>(
            "registerLeaderCertification", Access.ADMIN, "registeredBy",
        ) { updateHiker.registerLeaderCertification(it) }
        register<TrailUsageReportQuery>("generateTrailUsageReport", Access.ADMIN, "requestedBy") {
            trailUsage.generateTrailUsageReport(it)
        }

        // --- Declencheurs du planificateur -----------------------------------
        // Exposes pour permettre le declenchement manuel demande par l'enonce,
        // sans attendre une echeance reelle.
        register<CloseHikeQuery>("closeHike", Access.ADMIN) { closeHike.closeHike(it) }
        register<SendHikeReminderQuery>("sendHikeReminder", Access.ADMIN) { query ->
            ReminderDTO(query.hikeId, sendHikeReminder.sendHikeReminder(query))
        }
    }

    operator fun get(name: String): Command? = commands[name]

    fun isAdmin(email: String?): Boolean = email != null && administrators.isAdmin(email)

    fun describe(): List<CommandDTO> = commands.values.map { command ->
        CommandDTO(
            name = command.name,
            access = command.access,
            serverSuppliedFields = command.actorFields,
            input = command.input?.kotlin?.primaryConstructor?.parameters.orEmpty()
                .mapNotNull { parameter ->
                    parameter.name?.let { FieldDTO(it, parameter.type.toString(), parameter.isOptional) }
                },
        )
    }
}

/**
 * Adaptateur web commun du CAR-HMS : un seul point d'entree qui route chaque
 * commande applicative par son nom.
 *
 * Il n'accede jamais aux depots ni au domaine. Les resultats passent par
 * `toResponse`, de sorte qu'aucun type du domaine n'est nomme ici.
 *
 * Active par le profil `web`, qui suppose la couche applicative cablee. Sans
 * cablage, le contexte Spring par defaut reste donc demarrable.
 */
@RestController
@RequestMapping("/api")
@Profile("web")
class WebController(
    private val catalog: CommandCatalog,
    private val json: ObjectMapper,
) {

    /** Invoque une commande. Le corps JSON porte les champs du DTO de requete. */
    @PostMapping("/command/{name}")
    fun command(
        @PathVariable name: String,
        @RequestBody(required = false) body: JsonNode?,
        actor: Principal?,
    ): ResponseEntity<Any> = dispatch(name, body, actor)

    /**
     * Invoque une commande de lecture avec les parametres de requete, pour que
     * les vues publiques de consultation restent adressables et cachables.
     */
    @GetMapping("/query/{name}")
    fun query(
        @PathVariable name: String,
        @RequestParam parameters: Map<String, String>,
        actor: Principal?,
    ): ResponseEntity<Any> = dispatch(name, json.valueToTree(parameters), actor)

    /** Decrit le catalogue : sert de manifeste au client Angular. */
    @GetMapping("/commands")
    fun commands(): List<CommandDTO> = catalog.describe()

    private fun dispatch(name: String, body: JsonNode?, actor: Principal?): ResponseEntity<Any> {
        val command = catalog[name]
            ?: return problem(HttpStatus.NOT_FOUND, "UNKNOWN_COMMAND", "Commande inconnue: $name")
        val node = body as? ObjectNode ?: json.createObjectNode()

        authorize(command, node, actor?.name)?.let { return it }

        val query = try {
            bind(command, node, actor?.name)
        } catch (invalid: Exception) {
            return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", invalid.message)
        }

        return try {
            // Un resultat optionnel absent (getTrailByName, par exemple) est un 404,
            // non un 200 au corps vide.
            val response = toResponse(command.invoke(query))
                ?: return problem(HttpStatus.NOT_FOUND, "NOT_FOUND", "Aucun resultat")
            ResponseEntity.status(command.status).body(response)
        } catch (denied: SecurityException) {
            problem(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Identifiants invalides")
        } catch (missing: NoSuchElementException) {
            problem(HttpStatus.NOT_FOUND, "NOT_FOUND", missing.message)
        } catch (invalid: IllegalArgumentException) {
            problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", invalid.message)
        } catch (refused: IllegalStateException) {
            // Regle metier refusee : adhesion inactive, niveau insuffisant,
            // echeance passee, organisateur requis, etc.
            problem(HttpStatus.CONFLICT, "RULE_VIOLATION", refused.message)
        }
    }

    /** Verifie l'acces avant toute invocation, pour que les refus soient des 401 ou 403. */
    private fun authorize(command: Command, body: ObjectNode, actor: String?): ResponseEntity<Any>? {
        if (command.access == Access.PUBLIC) return null
        if (actor == null) {
            return problem(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Connexion requise")
        }
        val admin = catalog.isAdmin(actor)
        if (command.access == Access.ADMIN && !admin) {
            return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Administrateur requis")
        }
        if (command.access == Access.SELF_OR_ADMIN && !admin) {
            val target = command.targetField?.let { body[it]?.asString() }
            if (target != null && !sameEmail(target, actor)) {
                return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "Acces non autorise")
            }
        }
        return null
    }

    /**
     * Construit le DTO de requete. L'identite de l'appelant ecrase les champs
     * d'acteur declares, de sorte qu'un corps JSON ne puisse jamais usurper un
     * autre utilisateur.
     */
    private fun bind(command: Command, body: ObjectNode, actor: String?): Any {
        val type = command.input ?: return Unit
        if (actor != null) command.actorFields.forEach { body.put(it, actor) }
        return json.treeToValue(body, type)
    }

    private fun problem(status: HttpStatus, error: String, message: String?): ResponseEntity<Any> =
        ResponseEntity.status(status).body(ErrorDTO(error, message))
}
