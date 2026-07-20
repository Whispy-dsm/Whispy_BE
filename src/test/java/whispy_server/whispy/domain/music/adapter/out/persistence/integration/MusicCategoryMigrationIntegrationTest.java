package whispy_server.whispy.domain.music.adapter.out.persistence.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * JAZZ 음악 카테고리 제거 마이그레이션의 데이터 정리와 스키마 변경을 검증합니다.
 */
@DisplayName("JAZZ 음악 카테고리 제거 마이그레이션 통합 테스트")
class MusicCategoryMigrationIntegrationTest {

    private static final String JDBC_URL =
            "jdbc:h2:mem:music-category-migration;MODE=MySQL;DB_CLOSE_DELAY=-1";

    /**
     * JAZZ 음악과 논리 FK 데이터만 삭제하고 다른 카테고리 데이터는 보존하는지 검증합니다.
     *
     * @throws SQLException 테스트 스키마 생성 또는 조회에 실패한 경우
     */
    @Test
    @DisplayName("JAZZ 음악과 참조 데이터를 삭제하고 ENUM에서 JAZZ를 제거한다")
    void whenMigrationRuns_thenJazzMusicAndReferencesAreRemoved() throws SQLException {
        // given
        DriverManagerDataSource dataSource = new DriverManagerDataSource(JDBC_URL, "sa", "");
        try (Connection connection = dataSource.getConnection()) {
            createSchema(connection);
            insertFixtures(connection);
        }

        // when
        new ResourceDatabasePopulator(
                new ClassPathResource("db/migration/V9__remove_jazz_music_category.sql")
        ).execute(dataSource);

        // then
        try (Connection connection = dataSource.getConnection()) {
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_music"))
                    .isEqualTo(1);
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_music WHERE category = 'SLEEP'"))
                    .isEqualTo(1);
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_music_like WHERE music_id = 1"))
                    .isZero();
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_listening_history WHERE music_id = 1"))
                    .isZero();
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_soundspace_music WHERE music_id = 1"))
                    .isZero();
            assertThat(countRows(connection, "SELECT COUNT(*) FROM tbl_music_like WHERE music_id = 2"))
                    .isEqualTo(1);
            assertThatThrownBy(() -> insertJazzMusic(connection))
                    .isInstanceOf(SQLException.class);
        }
    }

    /**
     * 마이그레이션 적용 전 MySQL 호환 테스트 스키마를 생성합니다.
     *
     * @param connection 테스트 데이터베이스 연결
     * @throws SQLException DDL 실행에 실패한 경우
     */
    private void createSchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE tbl_music (
                        id BIGINT PRIMARY KEY,
                        category ENUM (
                            'AMBIENT',
                            'BREATHE',
                            'DRONE',
                            'JAZZ',
                            'MELODY',
                            'NATURE',
                            'SLEEP'
                        ) NOT NULL
                    )
                    """);
            statement.execute("CREATE TABLE tbl_music_like (id BIGINT PRIMARY KEY, music_id BIGINT NOT NULL)");
            statement.execute("CREATE TABLE tbl_listening_history (id BIGINT PRIMARY KEY, music_id BIGINT NOT NULL)");
            statement.execute("CREATE TABLE tbl_soundspace_music (id BIGINT PRIMARY KEY, music_id BIGINT NOT NULL)");
        }
    }

    /**
     * 삭제 대상 JAZZ 음악과 보존 대상 SLEEP 음악 및 참조 데이터를 저장합니다.
     *
     * @param connection 테스트 데이터베이스 연결
     * @throws SQLException fixture 저장에 실패한 경우
     */
    private void insertFixtures(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO tbl_music (id, category) VALUES (1, 'JAZZ'), (2, 'SLEEP')");
            statement.executeUpdate("INSERT INTO tbl_music_like (id, music_id) VALUES (1, 1), (2, 2)");
            statement.executeUpdate("INSERT INTO tbl_listening_history (id, music_id) VALUES (1, 1), (2, 2)");
            statement.executeUpdate("INSERT INTO tbl_soundspace_music (id, music_id) VALUES (1, 1), (2, 2)");
        }
    }

    /**
     * 주어진 조회 쿼리의 단일 집계 값을 반환합니다.
     *
     * @param connection 테스트 데이터베이스 연결
     * @param query 단일 숫자를 반환하는 조회 쿼리
     * @return 조회된 행 수
     * @throws SQLException 조회에 실패한 경우
     */
    private int countRows(Connection connection, String query) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(query)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }

    /**
     * 마이그레이션 이후 제거된 JAZZ 값을 저장합니다.
     *
     * @param connection 테스트 데이터베이스 연결
     * @throws SQLException JAZZ가 ENUM 정의에서 제거되어 항상 발생
     */
    private void insertJazzMusic(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO tbl_music (id, category) VALUES (3, 'JAZZ')");
        }
    }
}
