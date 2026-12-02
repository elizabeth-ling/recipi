package com.recipi.support;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base class for integration tests. Postgres, Redis and MinIO run as singleton containers, started
 * once per JVM and shared by every test class (Ryuk removes them when the JVM exits).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestClockConfig.class, TestData.class, AuthHelper.class})
public abstract class IntegrationTest {

    public static final String POSTGRES_IMAGE = "pgvector/pgvector:pg16";
    public static final String REDIS_IMAGE = "redis:7.4.12-alpine";
    public static final String MINIO_IMAGE = Images.MINIO;

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(
                            DockerImageName.parse(POSTGRES_IMAGE)
                                    .asCompatibleSubstituteFor("postgres"))
                    .withDatabaseName("recipi")
                    .withUsername("recipi")
                    .withPassword("recipi");

    protected static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE)).withExposedPorts(6379);

    protected static final MinIOContainer MINIO =
            new MinIOContainer(
                    DockerImageName.parse(MINIO_IMAGE).asCompatibleSubstituteFor("minio/minio"));

    static {
        POSTGRES.start();
        REDIS.start();
        MINIO.start();
    }

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add(
                "spring.data.redis.url",
                () -> "redis://" + REDIS.getHost() + ":" + REDIS.getMappedPort(6379));
        registry.add("recipi.s3.endpoint", MINIO::getS3URL);
        registry.add("recipi.s3.access-key", MINIO::getUserName);
        registry.add("recipi.s3.secret-key", MINIO::getPassword);
        registry.add("recipi.s3.region", () -> "us-east-1");
    }

    @LocalServerPort protected int port;

    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected StringRedisTemplate redis;
    @Autowired protected MutableClock clock;
    @Autowired protected TestData testData;
    @Autowired protected AuthHelper authHelper;

    /** {@link RestClient} pointed at the random server port; never throws on 4xx/5xx. */
    protected RestClient http;

    /** JSON helpers on top of {@link #http}. */
    protected Api api;

    /** Every test starts with empty tables, an empty Redis, and the clock at the real time. */
    @BeforeEach
    void resetState() {
        List<String> tables =
                jdbc.queryForList(
                        "SELECT tablename FROM pg_tables WHERE schemaname = 'public'"
                                + " AND tablename <> 'flyway_schema_history'",
                        String.class);
        if (!tables.isEmpty()) {
            jdbc.execute("TRUNCATE " + String.join(", ", tables) + " CASCADE");
        }
        redis.execute(
                (org.springframework.data.redis.core.RedisCallback<Void>)
                        connection -> {
                            connection.serverCommands().flushAll();
                            return null;
                        });
        clock.reset();
    }

    @BeforeEach
    void setUpHttpClient() {
        http =
                RestClient.builder()
                        .baseUrl("http://localhost:" + port)
                        .defaultStatusHandler(status -> true, (request, response) -> {})
                        .build();
        api = new Api(http);
    }
}
