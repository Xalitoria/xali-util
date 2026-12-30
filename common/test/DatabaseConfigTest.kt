import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import com.xalitoria.util.config.DatabaseConfig
import com.xalitoria.util.config.DatabaseType
import com.xalitoria.util.config.databaseType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseConfigTest {
    @Test
    fun `DatabaseType parses all supported engines and the postgres alias`() {
        assertEquals(DatabaseType.SQLITE, DatabaseType.of("sqlite"))
        assertEquals(DatabaseType.MARIADB, DatabaseType.of(" MariaDB "))
        assertEquals(DatabaseType.MYSQL, DatabaseType.of("MYSQL"))
        assertEquals(DatabaseType.POSTGRESQL, DatabaseType.of("postgresql"))
        assertEquals(DatabaseType.POSTGRESQL, DatabaseType.of("postgres"))
        assertEquals(DatabaseType.POSTGRESQL, DatabaseType.of("  POSTGRES  "))

        assertFalse(DatabaseType.SQLITE.isRemote)
        assertTrue(DatabaseType.MARIADB.isRemote)
        assertTrue(DatabaseType.MYSQL.isRemote)
        assertTrue(DatabaseType.POSTGRESQL.isRemote)

        val err = assertFailsWith<IllegalArgumentException> { DatabaseType.of("oracle") }
        assertTrue("postgresql" in err.message.orEmpty())
    }

    @Test
    fun `Remote builds validated JDBC URLs and driver classes for every remote engine`() {
        val pg =
            DatabaseConfig.Remote(
                host = "pg.example.com",
                port = 5432,
                database = "xali",
                username = "postgres",
                password = "secret",
                useSsl = false,
            )
        assertEquals(
            "jdbc:postgresql://pg.example.com:5432/xali?sslmode=disable",
            pg.jdbcUrl(DatabaseType.POSTGRESQL),
        )
        assertEquals(
            "jdbc:postgresql://pg.example.com:5432/xali?sslmode=verify-full",
            pg.copy(useSsl = true).jdbcUrl(DatabaseType.POSTGRESQL),
        )
        assertEquals("org.postgresql.Driver", pg.driverClass(DatabaseType.POSTGRESQL))
        assertEquals(
            "jdbc:postgresql://[::1]:5432/xali?sslmode=verify-full",
            pg.copy(host = "[::1]", useSsl = true).jdbcUrl(DatabaseType.POSTGRESQL),
        )

        assertEquals(
            "jdbc:mariadb://pg.example.com:5432/xali?sslMode=verify-full",
            pg.copy(useSsl = true).jdbcUrl(DatabaseType.MARIADB),
        )
        assertEquals("org.mariadb.jdbc.Driver", pg.driverClass(DatabaseType.MARIADB))
        assertEquals(
            "jdbc:mysql://pg.example.com:5432/xali?sslMode=VERIFY_IDENTITY",
            pg.copy(useSsl = true).jdbcUrl(DatabaseType.MYSQL),
        )
        assertEquals("com.mysql.cj.jdbc.Driver", pg.driverClass(DatabaseType.MYSQL))

        assertFailsWith<IllegalArgumentException> { pg.jdbcUrl(DatabaseType.SQLITE) }
        assertFailsWith<IllegalArgumentException> { pg.driverClass(DatabaseType.SQLITE) }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(port = 0).jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(port = 65536).jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(host = "pg.example.com?socketFactory=evil").jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(host = "a.example.com,b.example.com").jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(database = "xali?sslmode=disable").jdbcUrl(DatabaseType.POSTGRESQL)
        }
        assertFailsWith<IllegalArgumentException> {
            pg.copy(host = "   ").jdbcUrl(DatabaseType.POSTGRESQL)
        }
    }

    @Test
    fun `DatabaseConfig round-trips remote PostgreSQL settings in YAML`() {
        val yaml =
            Yaml(configuration = YamlConfiguration(strictMode = false, encodeDefaults = true))
        val original =
            DatabaseConfig(
                type = "postgresql",
                tablePrefix = "xali_",
                remote =
                    DatabaseConfig.Remote(
                        host = "10.0.0.5",
                        port = 5432,
                        database = "xalidb",
                        username = "postgres",
                        password = "pw",
                        useSsl = true,
                        poolSize = 8,
                    ),
            )
        val encoded = yaml.encodeToString(DatabaseConfig.serializer(), original)
        assertTrue("remote:" in encoded)
        assertFalse("mysql:" in encoded)
        val decoded = yaml.decodeFromString(DatabaseConfig.serializer(), encoded)
        assertEquals(original, decoded)
        assertEquals(DatabaseType.POSTGRESQL, decoded.databaseType)
    }
}
