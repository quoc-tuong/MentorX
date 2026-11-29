import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class ResetDB {
    public static void main(String[] args) throws Exception {
        String url = "jdbc:postgresql://db.rfpuddfvnoaugeppluex.supabase.co:5432/postgres?sslmode=require";
        String user = "postgres";
        String password = "MentorXToday@2026";
        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement stmt = conn.createStatement()) {
            stmt.execute("DROP SCHEMA public CASCADE;");
            stmt.execute("CREATE SCHEMA public;");
            System.out.println("Schema public dropped and recreated.");
        }
    }
}
