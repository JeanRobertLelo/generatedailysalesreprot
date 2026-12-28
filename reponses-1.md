# Rapport quotidien avec JpaPagingItemReader, contrôleur REST et scheduler

Complément à [reponses.md](reponses.md). Ce document propose des changements à intégrer ultérieurement. Aucun fichier existant n’a été modifié. Les exemples ciblent Spring Batch 6 et restent à compiler et tester dans le projet.

## 1. Deux façons de lancer le même rapport

Un seul appel **POST /api/reports/generate?date=2026-12-26** génère le CSV puis le PDF pour la journée demandée. Sans date, le contrôleur utilise la veille, comme le scheduler de 00 h 05 à Paris. Le téléchargement reste une opération GET séparée, décrite dans le premier guide.

~~~mermaid
flowchart TD
    A["POST /api/reports/generate"] --> C[SalesReportService]
    B["SalesReportScheduler · 00 h 05"] --> C
    C --> D[dailySalesReportJob]
    D --> E["generateSalesCsvStep · JPA → commercial → CSV"]
    E -->|Succès| F["generateSalesPdfStep · CSV → PDF"]
~~~

Le [writer actuel](src/main/java/fr/cwl/dailysalesreport/batch/SalesReportWriter.java) écrit le CSV. [SalesReportSummary](src/main/java/fr/cwl/dailysalesreport/batch/SalesReportSummary.java) lit ce fichier pour calculer les totaux et produire le PDF. Le contrôleur ne doit donc pas appeler ces classes directement. Le job existant garantit l’ordre des étapes et transmet le même horodatage aux deux fichiers.

## 2. SalesReportReader.java

Proposition pour remplacer la lecture JDBC de [SalesReportReader](src/main/java/fr/cwl/dailysalesreport/batch/SalesReportReader.java). Le [builder JPA Spring Batch](https://docs.spring.io/spring-batch/reference/api/org/springframework/batch/infrastructure/item/database/builder/JpaPagingItemReaderBuilder.html) reçoit une requête JPQL et les paramètres de lecture.

~~~java
package fr.cwl.dailysalesreport.batch;

import fr.cwl.dailysalesreport.domain.Sale;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.database.JpaPagingItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SalesReportReader {
    @Bean
    @StepScope
    public JpaPagingItemReader<Sale> salesReader(
            EntityManagerFactory entityManagerFactory,
            @Value("#{jobParameters['reportDate']}") String reportDate) {

        return new JpaPagingItemReaderBuilder<Sale>()
                .name("salesReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("""
                    select s from Sale s
                    where s.saleDate = :reportDate
                    order by s.id asc
                    """)
                .parameterValues(Map.of("reportDate", LocalDate.parse(reportDate)))
                .pageSize(100)
                .saveState(true)
                .build();
    }
}
~~~

- JPQL emploie le nom de l’entité `Sale` et les propriétés Java `saleDate` et `id`. JPA effectue le mapping. Le `DataSource` et le `RowMapper` disparaissent du reader.
- L’entité actuelle utilise le nom implicite `sale`. La [migration V2](src/main/resources/db/migration/V2__sales_schema.sql) fournit la vue `sale` sur `sales`. Vérifier sa présence en base. Pour cibler directement la table, une future évolution peut déclarer `@Table(name = "sales")` sur l’entité.
- La taille de page de 100 correspond au lot de traitement actuel. Pour 500 ventes, on obtient cinq pages non vides. Le tri par identifiant unique stabilise la pagination. Les ventes de la journée devraient être figées pendant la lecture, car des suppressions ou modifications concurrentes peuvent décaler les pages.
- Le processor conserve les règles North → John Doe, South → Jane Smith, East → Mike Johnson, West → Sarah Williams et General Sales par défaut.

## 3. SalesReportJobConfig.java

Dans [SalesReportJobConfig](src/main/java/fr/cwl/dailysalesreport/batch/SalesReportJobConfig.java), remplacer l’import JDBC par celui du reader JPA et changer le type du paramètre de la première étape. Conserver le bean du job et la seconde étape.

~~~java
import org.springframework.batch.infrastructure.item.database.JpaPagingItemReader;
~~~

~~~java
@Bean
public Step generateSalesCsvStep(
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        JpaPagingItemReader<Sale> salesReader,
        SalesReportProcessor processor,
        FlatFileItemWriter<SaleReportDTO> salesWriter) {

    return new StepBuilder("generateSalesCsvStep", jobRepository)
            .<Sale, SaleReportDTO>chunk(100)
            .transactionManager(transactionManager)
            .reader(salesReader)
            .processor(processor)
            .writer(salesWriter)
            .build();
}
~~~

Conserver la séquence `.start(generateSalesCsvStep).next(generateSalesPdfStep)`. Les classes batch consultées ne montrent pas leurs imports. Il faudra les compléter à l’intégration et vérifier les dépendances JPA, Commons CSV et OpenPDF.

## 4. service/SalesReportService.java

Le service prépare les paramètres une seule fois pour les deux déclencheurs. Il utilise [JobOperator.start](https://docs.spring.io/spring-batch/reference/api/org/springframework/batch/core/launch/JobOperator.html). La date métier est le paramètre identifiant. Le timestamp est utilisé pour les noms des fichiers.

~~~java
package fr.cwl.dailysalesreport.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SalesReportService {
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("ddMMyyyyHHmmss");
    private final JobOperator operator;
    private final Job job;
    private final ZoneId zone;

    public SalesReportService(JobOperator operator,
            @Qualifier("dailySalesReportJob") Job job,
            @Value("${sales.report.zone}") String zone) {
        this.operator = operator;
        this.job = job;
        this.zone = ZoneId.of(zone);
    }

    public record Result(long executionId, LocalDate reportDate,
                         String status, String timestamp) {}

    public Result generate(LocalDate requestedDate) throws Exception {
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate date = requestedDate == null
                ? now.toLocalDate().minusDays(1) : requestedDate;
        String timestamp = now.format(STAMP);

        var parameters = new JobParametersBuilder()
                .addString("reportDate", date.toString(), true)
                .addString("timestamp", timestamp, false)
                .toJobParameters();

        JobExecution execution = operator.start(job, parameters);
        return new Result(execution.getId(), date,
                execution.getStatus().name(), timestamp);
    }
}
~~~

## 5. controller/SalesReportController.java

Si le contrôleur de téléchargement du premier guide est déjà intégré, ajouter la méthode POST dans cette même classe et conserver son GET. Exemple autonome pour la génération des deux formats.

~~~java
package fr.cwl.dailysalesreport.controller;

import fr.cwl.dailysalesreport.service.SalesReportService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class SalesReportController {
    private final SalesReportService service;

    public SalesReportController(SalesReportService service) {
        this.service = service;
    }

    @PostMapping("/generate")
    public ResponseEntity<SalesReportService.Result> generate(
            @RequestParam(name = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date) throws Exception {

        var result = service.generate(date);
        HttpStatus status = switch (result.status()) {
            case "COMPLETED" -> HttpStatus.OK;
            case "STARTING", "STARTED" -> HttpStatus.ACCEPTED;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        return ResponseEntity.status(status).body(result);
    }
}
~~~

Un lancement synchrone attend la fin du job. Pour un lancement asynchrone, configurer un exécuteur adapté et prévoir un GET de suivi par identifiant d’exécution. Une réponse 202 indique uniquement que le traitement est en cours. Protéger la génération par authentification et autorisation avant exposition sur le VPS.

## 6. config/SalesReportScheduler.java

~~~java
package fr.cwl.dailysalesreport.config;

import fr.cwl.dailysalesreport.service.SalesReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class SalesReportScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(SalesReportScheduler.class);
    private final SalesReportService service;

    public SalesReportScheduler(SalesReportService service) {
        this.service = service;
    }

    @Scheduled(cron = "${sales.report.cron}", zone = "${sales.report.zone}")
    public void generateDailyReport() throws Exception {
        var result = service.generate(null);
        LOG.info("Rapport du {} - exécution {} - statut {}",
                result.reportDate(), result.executionId(), result.status());
    }
}
~~~

Activer la planification une seule fois. Si un scheduler existe déjà dans une autre classe, lui faire déléguer le lancement au service commun pour éviter deux déclenchements.

## 7. Configuration à prévoir

Le [YAML actuel](src/main/resources/application.yaml) fournit `sales.report.path`. Le writer et la tâche PDF attendent `sales.report.directory`, qui représente le dossier seul. Fusionner ces propriétés avec les sections existantes lors de l’intégration.

~~~yaml
spring:
  batch:
    job:
      enabled: false
    jdbc:
      initialize-schema: never

sales:
  report:
    directory: ${SALES_REPORT_DIRECTORY:./reports}
    cron: "${SALES_REPORT_CRON:0 5 0 * * *}"
    zone: Europe/Paris
~~~

Conserver la configuration de la datasource, de JPA et de Flyway. Sur Ubuntu, définir `SALES_REPORT_DIRECTORY=/var/lib/dailysalesreport/reports` et donner au compte du service les permissions nécessaires.

## 8. Essais après intégration

Sous PowerShell, choisir une des deux commandes si elles correspondent à la même journée.

~~~powershell
Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/reports/generate'
Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/reports/generate?date=2026-12-26'
~~~

Exemple de réponse après succès pour un lancement le 27 décembre 2026 à 00 h 05.

~~~json
{
  "executionId": 42,
  "reportDate": "2026-12-26",
  "status": "COMPLETED",
  "timestamp": "27122026000500"
}
~~~

~~~text
reports/
├── daily-sales-report_27122026000500.csv
└── daily-sales-report_27122026000500.pdf
~~~

| Cas | Vérification |
|---|---|
| 500 ventes de test seules | 500 lignes de données et une ligne d’en-têtes CSV, 500 ventes dans le PDF |
| 101 ventes | La deuxième page contient une vente, sans doublon |
| Plusieurs dates | Seule la journée demandée apparaît |
| Date absente | La veille selon Europe/Paris, comme pour le scheduler |
| Date mal formée | HTTP 400 |
| Échec CSV | L’étape PDF ne démarre pas |
| Succès | Même horodatage, mêmes ventes et même total dans les deux fichiers |

## 9. Relances et concurrence à traiter avant production

- **Même journée.** Conserver les métadonnées Spring Batch dans PostgreSQL pour partager l’historique des lancements. Une journée déjà terminée correspond à une instance déjà traitée. Prévoir un gestionnaire d’exceptions pour renvoyer HTTP 409 si le job est déjà terminé ou en cours et traiter ce cas explicitement dans le scheduler. L’exemple minimal laisse remonter les exceptions.
- **Échec PDF.** Relancer l’exécution échouée avec son horodatage initial via la fonction de reprise de JobOperator. Un nouveau POST avec un nouveau timestamp pourrait rechercher un CSV inexistant si la première étape est déjà terminée.
- **Deux dates lancées la même seconde.** Les noms imposés sont précis à la seconde. Avant d’accepter des lancements concurrents, réserver le nom de base de manière atomique, par exemple via une contrainte unique en base, et refuser une collision ou attendre la seconde suivante. Le service d’exemple ne réserve pas les noms.
- **Publication.** N’autoriser le téléchargement que lorsque les deux fichiers sont prêts. Pour les métadonnées, le stockage et le GET de téléchargement, voir les sections 7 à 9 de [reponses.md](reponses.md).
