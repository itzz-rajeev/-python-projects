package com.bibleauction.question;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.bibleauction.game.domain.QuestionData;
import com.bibleauction.game.engine.QuestionProvider;
import com.bibleauction.persistence.entity.QuestionEntity;
import com.bibleauction.persistence.repository.QuestionRepository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Loads the question bank. On startup every entry of {@code questions/questions.json} is upserted into the
 * {@code question} table (so adding a question is: edit the JSON, restart), then active questions are
 * cached in memory for fast, lock-free picking.
 */
@Service
public class QuestionService implements QuestionProvider {
    private static final Logger log = LoggerFactory.getLogger(QuestionService.class);
    static final String SEED_FILE = "questions/questions.json";

    private final QuestionRepository repository;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;
    private final Clock clock;
    private volatile List<QuestionData> cache = List.of();

    public QuestionService(QuestionRepository repository, ObjectMapper objectMapper, TransactionTemplate tx,
                           Clock clock) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.tx = tx;
        this.clock = clock;
    }

    @EventListener(ApplicationStartedEvent.class)
    @Order(0)
    public void seedAndLoad() {
        List<QuestionSeed> seeds = readSeedFile();
        validate(seeds);
        tx.executeWithoutResult(status -> {
            for (QuestionSeed seed : seeds) {
                QuestionEntity entity = repository.findById(seed.id()).orElseGet(() -> new QuestionEntity(seed.id()));
                entity.update(seed.category(), seed.difficulty(), seed.question(), seed.answer(),
                        String.join("|", seed.acceptedAnswers() == null ? List.of() : seed.acceptedAnswers()),
                        seed.explanation(), seed.reference(), seed.hint(),
                        seed.active() == null || seed.active(), clock.instant());
                repository.save(entity);
            }
        });
        reload();
        log.info("Question bank ready: {} active questions", cache.size());
    }

    public void reload() {
        cache = repository.findByActiveTrue().stream().map(QuestionService::toData).toList();
    }

    public int size() {
        return cache.size();
    }

    @Override
    public QuestionData pick(Set<String> excludeIds, int roundNumber, int totalRounds, String previousCategory) {
        List<QuestionData> unused = cache.stream().filter(q -> !excludeIds.contains(q.id())).toList();
        if (unused.isEmpty()) {
            throw new IllegalStateException("The question bank has run out of unused questions");
        }
        String target = targetDifficulty(roundNumber, totalRounds);
        List<QuestionData> pool = unused.stream()
                .filter(q -> q.difficulty().equals(target))
                .filter(q -> !q.category().equals(previousCategory))
                .toList();
        if (pool.isEmpty()) {
            pool = unused.stream().filter(q -> q.difficulty().equals(target)).toList();
        }
        if (pool.isEmpty()) {
            pool = unused;
        }
        return pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }

    /** Difficulty ramps up through the game: easy openers, expert finale. */
    static String targetDifficulty(int roundNumber, int totalRounds) {
        double progress = totalRounds <= 1 ? 1 : (double) (roundNumber - 1) / (totalRounds - 1);
        if (progress < 0.3) {
            return "EASY";
        }
        if (progress < 0.6) {
            return "MEDIUM";
        }
        if (progress < 0.9) {
            return "HARD";
        }
        return "EXPERT";
    }

    private List<QuestionSeed> readSeedFile() {
        try (InputStream in = new ClassPathResource(SEED_FILE).getInputStream()) {
            return objectMapper.readValue(in, new TypeReference<List<QuestionSeed>>() { });
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + SEED_FILE, e);
        }
    }

    static void validate(List<QuestionSeed> seeds) {
        Set<String> ids = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (QuestionSeed q : seeds) {
            if (q.id() == null || !ids.add(q.id())) {
                problems.add("duplicate or missing id: " + q.id());
            }
            if (!QuestionCategories.CATEGORIES.contains(q.category())) {
                problems.add(q.id() + ": unknown category " + q.category());
            }
            if (!QuestionCategories.DIFFICULTIES.contains(q.difficulty())) {
                problems.add(q.id() + ": unknown difficulty " + q.difficulty());
            }
            if (blank(q.question()) || blank(q.answer()) || blank(q.explanation()) || blank(q.reference())) {
                problems.add(q.id() + ": question, answer, explanation and reference are required");
            }
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Invalid question bank: " + String.join("; ", problems));
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static QuestionData toData(QuestionEntity e) {
        List<String> accepted = e.getAcceptedAnswers() == null || e.getAcceptedAnswers().isBlank()
                ? List.of()
                : Arrays.stream(e.getAcceptedAnswers().split("\\|")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new QuestionData(e.getId(), e.getCategory(), e.getDifficulty(), e.getText(), e.getAnswer(), accepted,
                e.getExplanation(), e.getScriptureRef(), e.getHint());
    }
}
