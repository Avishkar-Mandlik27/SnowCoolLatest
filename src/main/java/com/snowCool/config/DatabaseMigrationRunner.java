//package com.snowCool.config;
//
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.ApplicationArguments;
//import org.springframework.boot.ApplicationRunner;
//import org.springframework.core.io.Resource;
//import org.springframework.core.io.ResourceLoader;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.stereotype.Component;
//
//import java.io.BufferedReader;
//import java.io.InputStreamReader;
//import java.nio.charset.StandardCharsets;
//import java.util.ArrayList;
//import java.util.List;
//
//@Component
//public class DatabaseMigrationRunner implements ApplicationRunner {
//
//    private final JdbcTemplate jdbcTemplate;
//    private final ResourceLoader resourceLoader;
//
//    @Value("${snowcool.db.migrate:true}")
//    private boolean migrate;
//
//    @Value("${snowcool.db.migration-script:classpath:db/scripts/snowcool_migration.sql}")
//    private String scriptLocation;
//
//    public DatabaseMigrationRunner(JdbcTemplate jdbcTemplate, ResourceLoader resourceLoader) {
//        this.jdbcTemplate = jdbcTemplate;
//        this.resourceLoader = resourceLoader;
//    }
//
//    @Override
//    public void run(ApplicationArguments args) throws Exception {
//        if (!migrate) return;
//        Resource resource = resourceLoader.getResource(scriptLocation);
//        if (!resource.exists()) return;
//        List<String> statements = loadStatements(resource);
//        for (String sql : statements) {
//            String s = sql.trim();
//            if (s.isEmpty()) continue;
//            try {
//                jdbcTemplate.execute(s);
//            } catch (Exception ex) {
//                // log and continue to keep script idempotent
//                System.err.println("[DB-MIGRATION] Failed statement: " + s);
//                ex.printStackTrace();
//            }
//        }
//        System.out.println("[DB-MIGRATION] Completed executing migration script: " + scriptLocation);
//    }
//
//    private List<String> loadStatements(Resource resource) throws Exception {
//        List<String> stmts = new ArrayList<>();
//        StringBuilder current = new StringBuilder();
//        boolean inSingleQuote = false;
//        boolean inDoubleQuote = false;
//        boolean inBlockComment = false;
//        boolean previousWasBackslash = false;
//
//        try (BufferedReader br = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
//            int chInt;
//            int previousChar = -1;
//            while ((chInt = br.read()) != -1) {
//                char ch = (char) chInt;
//
//                // Handle block comments /* ... */
//                if (inBlockComment) {
//                    if (previousChar == '*' && ch == '/') {
//                        inBlockComment = false;
//                        ch = 0; // swallow this char
//                    }
//                    previousChar = chInt;
//                    continue;
//                }
//
//                // Detect start of block comment when not in quotes
//                if (!inSingleQuote && !inDoubleQuote && previousChar == '/' && ch == '*') {
//                    // remove the preceding '/'
//                    if (current.length() > 0) current.setLength(current.length() - 1);
//                    inBlockComment = true;
//                    previousChar = chInt;
//                    continue;
//                }
//
//                // Line comments: handle -- and // when not in quotes
//                if (!inSingleQuote && !inDoubleQuote) {
//                    if (previousChar == '-' && ch == '-') {
//                        // remove the preceding '-'
//                        if (current.length() > 0) current.setLength(current.length() - 1);
//                        // skip until end of line
//                        while (chInt != -1 && ch != '\n') {
//                            chInt = br.read();
//                            ch = (char) chInt;
//                        }
//                        previousChar = -1;
//                        previousWasBackslash = false;
//                        continue;
//                    }
//                    if (previousChar == '/' && ch == '/') {
//                        // remove the preceding '/'
//                        if (current.length() > 0) current.setLength(current.length() - 1);
//                        // skip until end of line
//                        while (chInt != -1 && ch != '\n') {
//                            chInt = br.read();
//                            ch = (char) chInt;
//                        }
//                        previousChar = -1;
//                        previousWasBackslash = false;
//                        continue;
//                    }
//                }
//
//                // Handle quotes and escapes
//                if (!inDoubleQuote && ch == '\'' && !previousWasBackslash) {
//                    inSingleQuote = !inSingleQuote;
//                } else if (!inSingleQuote && ch == '"' && !previousWasBackslash) {
//                    inDoubleQuote = !inDoubleQuote;
//                }
//
//                current.append(ch);
//
//                // Statement terminator ; outside of quotes/comments
//                if (ch == ';' && !inSingleQuote && !inDoubleQuote) {
//                    String statement = current.toString().trim();
//                    if (!statement.isEmpty()) {
//                        stmts.add(statement);
//                    }
//                    current.setLength(0);
//                }
//
//                // Track escapes for quotes
//                previousWasBackslash = (ch == '\\') && !previousWasBackslash; // only true if single backslash, resets on next char
//                if (ch != '\\') {
//                    previousWasBackslash = false;
//                }
//
//                previousChar = chInt;
//            }
//
//            String trailing = current.toString().trim();
//            if (!trailing.isEmpty()) {
//                stmts.add(trailing);
//            }
//        }
//        return stmts;
//    }
//}
