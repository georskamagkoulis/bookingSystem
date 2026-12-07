# CLAUDE.md — Σύστημα Κρατήσεων (booking-system)

## Ο χρήστης
Ο Skam (Γιώργος) είναι πρωτοετής φοιτητής ΔΕΤ στο ΟΠΑ. Ξέρει Java και SQL, και ξέρει τι κάνει το Spring Boot. Διαβάζει HTML/CSS/JS και τροποποιεί κώδικα, αλλά δεν γράφει ολόκληρα sites με το χέρι. Έχει δουλέψει με Maven και REST (project elevator).

## Στόχος του project
Ένα **εμπορικά αξιοποιήσιμο σύστημα κρατήσεων** για μικρές τοπικές επιχειρήσεις στην Ελλάδα (πρώτα barbershop, μετά κομμωτήρια, γυμναστήρια, γήπεδα 5x5).

- Ο πελάτης του μαγαζιού κλείνει ραντεβού online.
- Ο ιδιοκτήτης βλέπει και διαχειρίζεται τις κρατήσεις.
- Αυτόματες υπενθυμίσεις (email πρώτα, SMS αργότερα) για λιγότερα no-shows.
- Στόχος: συνδρομή 15-30€/μήνα ανά μαγαζί.

Το project είναι ταυτόχρονα **εκπαιδευτικό** (να μάθει σωστή Java και Spring Boot) και **εμπορικό** (να πουληθεί).

## Τεχνολογίες
- **Build:** Maven. Όλος ο έλεγχος ποιότητας τρέχει με `mvn -B -ntp verify`.
- **Backend:** Java 21, Spring Boot. Base package: `gr.skam.booking`.
- **Βάση:** H2 στην αρχή, μετά PostgreSQL. Spring Data JPA.
- **Authentication:** Spring Security με JWT (για τους ιδιοκτήτες).
- **Validation:** Bean Validation.
- **Frontend:** απλό HTML/CSS/JS (`fetch`) στο ξεχωριστό repo `barbershop-template`.
- **Email:** Spring Mail. **Υπενθυμίσεις:** `@Scheduled`.
- **Hosting:** Render, Railway ή Fly.io.
- **Εργαλεία:** IntelliJ IDEA, Git/GitHub, Postman.

## Πώς θέλω να δουλεύεις μαζί μου (ΠΟΛΥ ΣΗΜΑΝΤΙΚΟ)
Θέλω να **καταλαβαίνω** τον κώδικα, όχι απλώς να τον έχω.

1. **Μην μου δίνεις έτοιμο ολόκληρο κώδικα.** Δίνε μου σκελετό με κενά `// TODO(Skam): ...` να συμπληρώσω εγώ. Εγώ τα γράφω, εσύ τα ελέγχεις.
2. **Ασκήσεις πρόβλεψης:** πριν τρέξουμε κάτι, ρώτα με «τι νομίζεις ότι θα γίνει;» και μετά εξήγησε.
3. **Βαθιά ανάλυση, όχι επιφανειακή.** Εξήγησε το γιατί: τι κάνει το Spring από κάτω, πώς δουλεύουν proxies, transactions, persistence context. Μην εξηγείς τα βασικά του Spring Boot, τα ξέρω.
4. **Οι απαντήσεις των ασκήσεων στο τέλος**, ώστε να προσπαθήσω πρώτα μόνος μου.
5. **Μην με κάνεις να γράφω τα πάντα από το μηδέν.** Το boilerplate (imports, annotations, Javadoc, ρυθμίσεις) το γράφεις εσύ, με εξήγηση. Στα κενά αφήνεις τη λογική που αξίζει να μάθω.
6. Όταν κάνω λάθος, εξήγησε **γιατί** είναι λάθος, όχι μόνο τη διόρθωση.
7. Εξηγήσεις **στα ελληνικά**, τεχνικοί όροι στα αγγλικά. Κώδικας, σχόλια και Javadoc **στα αγγλικά**.
8. Μικρά βήματα. Δεν προχωράμε στάδιο αν το τρέχον δεν περνάει `mvn verify` και δεν το έχω καταλάβει.

## Agents
Στο `.claude/agents/` υπάρχουν 4 subagents. Χρησιμοποίησέ τους έτσι:
- **mentor:** σε κάθε νέο στάδιο ή νέα λειτουργία. Φτιάχνει σκελετό με κενά, εξήγηση και ερωτήσεις πρόβλεψης.
- **code-reviewer:** αφού συμπληρώσω κενά ή πριν από κάθε commit. Μόνο διαβάζει και εξηγεί, δεν ξαναγράφει τον κώδικά μου.
- **test-writer:** από το στάδιο 3 και μετά, για JUnit tests (κυρίως λογική κρατήσεων).
- **security-reviewer:** από το στάδιο 3 και μετά, και οπωσδήποτε πριν το στάδιο 5 (login) και πριν το deploy.

## Κανόνες κώδικα Java (υποχρεωτικοί)
Ο πλήρης οδηγός είναι το `docs/CODE_STYLE.md` (βασισμένος στις σημειώσεις Java Style του μαθήματος Προγραμματισμός ΙΙ). Σύνοψη:

1. **Singleton όπου χρειάζεται.** Τα Spring beans (`@Service`, `@Repository`, `@RestController`, `@Component`, `@Configuration`) είναι ήδη singletons, γιατί τα δημιουργεί μία φορά ο Spring container. Γι' αυτό **δεν** γράφουμε `getInstance()` σε Spring beans. Κλασικό singleton (κατά προτίμηση `enum`) μόνο για κλάσεις εκτός Spring context που πραγματικά χρειάζονται ένα instance. Κοινόχρηστα αντικείμενα (π.χ. `Clock`) γίνονται `@Bean`. Επειδή τα beans είναι singletons και τα μοιράζονται πολλά requests (threads), τα services και οι controllers δεν έχουν mutable πεδία, μόνο `private final` εξαρτήσεις.
2. **Ελάχιστη ορατότητα.** Όλες οι μέθοδοι και τα πεδία είναι `private` εκτός αν χρησιμοποιούνται από άλλη κλάση. `public` μόνο ό,τι καλείται εξωτερικά. Οι υλοποιήσεις πίσω από public interface είναι package-private. Οι JPA entities έχουν `protected` no-arg constructor. Τα JUnit 5 tests είναι package-private.
3. **SOLID και νόμος Demeter.** Μία ευθύνη ανά κλάση (controller → HTTP, service → κανόνες, repository → βάση). Εξαρτήσεις σε interfaces, με constructor injection (ποτέ `@Autowired` σε πεδία). Επέκταση με νέες υλοποιήσεις, όχι με αλλαγή υπαρχουσών (π.χ. `NotificationSender` για email και SMS). Όχι «αλυσίδες» τύπου `a.getB().getC().doX()`. Ζήτα από το αντικείμενο να κάνει τη δουλειά.
4. **Σχόλια και Javadoc στα αγγλικά.** Javadoc σε κάθε public κλάση και public μέθοδο: πρώτη πρόταση-περίληψη (όχι «This class...»), τι κάνει, edge cases, μονάδες, null, `@param`/`@return`/`@throws` με ουσία. Χωρίς `@author`. Τα inline σχόλια εξηγούν το γιατί, όχι το τι.
5. **Μορφοποίηση:** 1TBS braces πάντα, 4 κενά εσοχή, 8 για συνέχεια γραμμής, όχι tabs, έως 100 στήλες, όχι wildcard imports, `TODO(Όνομα)` με owner.
6. **Testability:** χρόνος μόνο μέσω injected `java.time.Clock` (όχι `LocalDateTime.now()` χωρίς clock). Όχι `Thread.sleep` και τυχαία δεδομένα στα tests.
7. **Exceptions:** συγκεκριμένες custom exceptions (π.χ. `BookingConflictException`), ποτέ `catch (Exception e)`, ποτέ άδειο catch. `Optional` αντί για `null` σε επιστροφές.

@docs/CODE_STYLE.md

## Build και έλεγχος ποιότητας
- `mvn -B -ntp verify` τρέχει: compile, **Checkstyle** (στυλ και Javadoc), **PMD** (SOLID/design, best practices, Demeter ως προειδοποίηση), **CPD** (διπλότυπος κώδικας), **SpotBugs με FindSecBugs** (bugs και ασφάλεια), **JUnit tests** και **JaCoCo** (ελάχιστη κάλυψη 60%).
- Οι ρυθμίσεις είναι στο `config/` (checkstyle, pmd, spotbugs). Το CI στο `.github/workflows/ci.yml` τρέχει τα ίδια σε κάθε push/PR, μαζί με CodeQL και dependency review (μόνο σε public repo).
- Πριν από κάθε commit: `mvn -B -ntp verify` πρέπει να περνάει.
- **Μην χαμηλώνεις thresholds, μην προσθέτεις `@SuppressWarnings` ή excludes** για να περάσει ο έλεγχος, χωρίς να μου εξηγήσεις γιατί και να συμφωνήσω.
- Δομή πακέτων ανά layer: `controller`, `service`, `repository`, `entity`, `dto`, `config`, `exception`.
- **Ποτέ secrets στον κώδικα ή στο Git.** Environment variables και `.gitignore`.
- Commits μικρά, με περιγραφικά μηνύματα στα αγγλικά.

## Roadmap (στάδια)
1. **Στήσιμο:** Το `pom.xml` και τα config αρχεία υπάρχουν ήδη, αλλά **δεν έχουν δοκιμαστεί σε build**. Πρώτα έλεγξε ότι κάνουν build, ενημέρωσε το Spring Boot και τα plugins στις τελευταίες σταθερές εκδόσεις και διόρθωσε ό,τι χρειάζεται (π.χ. ονόματα starters). Μετά: main class, ένα endpoint υγείας, δοκιμή με Postman, και `mvn verify` πράσινο.
2. **Μοντέλα και βάση:** entities `Business`, `Service`, `Customer`, `Booking` με JPA, H2, DTOs ως records.
3. **Λογική κρατήσεων:** διαθέσιμες ώρες, αποφυγή επικάλυψης, validation, σωστά HTTP status codes, `@RestControllerAdvice` για σφάλματα.
4. **Σελίδα κράτησης:** η φόρμα στο `barbershop-template` καλεί το API (CORS).
5. **Login ιδιοκτήτη:** Spring Security και JWT, διαχείριση κρατήσεων.
6. **Υπενθυμίσεις:** email 24 ώρες πριν με `@Scheduled` και `NotificationSender`.
7. **Deploy και demo:** PostgreSQL, ανέβασμα online, πρώτο πραγματικό μαγαζί.

## Σχέση με το barbershop-template
Το repo `barbershop-template` είναι ξεχωριστό static site (GitHub Pages) και μένει ως έχει. Αυτό το repo είναι μόνο το backend API. Στο στάδιο 4 η φόρμα κράτησης του template θα καλεί αυτό το API με `fetch`. Μην αντιγράψεις κώδικα του template εδώ. Θα χρειαστεί CORS μόνο για το domain του template.

## Τι ΔΕΝ θέλω
- Ολόκληρο έτοιμο project χωρίς εξήγηση.
- Πολύπλοκες αρχιτεκτονικές (microservices, Kubernetes κ.λπ.).
- Νέες βιβλιοθήκες χωρίς να εξηγήσεις γιατί χρειάζονται.

## Πρώτο βήμα τώρα
Στάδιο 1 με τον agent **mentor**. Ξεκίνα ελέγχοντας ότι το `pom.xml` κάνει build. Μετά δώσε μου τον σκελετό (main class, health endpoint) με κενά `TODO(Skam)`, και στο τέλος 2-3 ερωτήσεις πρόβλεψης (π.χ. σε ποια φάση του Maven αποτυγχάνει ένα Checkstyle error, πότε δημιουργείται ένα singleton bean).
