import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class Main {
    enum TokenType {
        L_BRACKET,
        R_BRACKET,
        L_BRACE,
        R_BRACE,
        COMMA,
        COLON,
        STRING,
        NUMBER,
        TRUE,
        FALSE,
        NULL,
        EOF,
        UNKNOWN
    }

    static class Token {
        final TokenType type;
        final String lexeme;
        final int line;
        final int column;

        Token(TokenType type, String lexeme, int line, int column) {
            this.type = type;
            this.lexeme = lexeme;
            this.line = line;
            this.column = column;
        }
    }

    static class Lexer {
        private final String source;
        private int pos = 0;
        private int line = 1;
        private int column = 1;

        Lexer(String source) {
            this.source = source;
        }

        List<Token> scanTokens() {
            List<Token> tokens = new ArrayList<>();
            Token token = nextToken();
            while (token.type != TokenType.EOF) {
                tokens.add(token);
                token = nextToken();
            }
            tokens.add(token);
            return tokens;
        }

        private Token nextToken() {
            skipWhitespace();

            int startLine = line;
            int startColumn = column;

            if (isAtEnd()) {
                return new Token(TokenType.EOF, "EOF", startLine, startColumn);
            }

            char c = advance();
            switch (c) {
                case '[':
                    return token(TokenType.L_BRACKET, "[", startLine, startColumn);
                case ']':
                    return token(TokenType.R_BRACKET, "]", startLine, startColumn);
                case '{':
                    return token(TokenType.L_BRACE, "{", startLine, startColumn);
                case '}':
                    return token(TokenType.R_BRACE, "}", startLine, startColumn);
                case ',':
                    return token(TokenType.COMMA, ",", startLine, startColumn);
                case ':':
                    return token(TokenType.COLON, ":", startLine, startColumn);
                case '"':
                    return stringToken(startLine, startColumn);
                default:
                    break;
            }

            if (Character.isDigit(c)) {
                return numberToken(c, startLine, startColumn);
            }

            if (Character.isLetter(c)) {
                return wordToken(c, startLine, startColumn);
            }

            return token(TokenType.UNKNOWN, Character.toString(c), startLine, startColumn);
        }

        private boolean isAtEnd() {
            return pos >= source.length();
        }

        private char peek() {
            return isAtEnd() ? '\0' : source.charAt(pos);
        }

        private char advance() {
            char current = source.charAt(pos++);
            if (current == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
            return current;
        }

        private void skipWhitespace() {
            while (!isAtEnd() && Character.isWhitespace(peek())) {
                advance();
            }
        }

        private Token token(TokenType type, String lexeme, int line, int column) {
            return new Token(type, lexeme, line, column);
        }

        private Token stringToken(int startLine, int startColumn) {
            StringBuilder lexeme = new StringBuilder("\"");

            while (!isAtEnd()) {
                char c = advance();
                lexeme.append(c);

                if (c == '"') {
                    return token(TokenType.STRING, lexeme.toString(), startLine, startColumn);
                }

                if (c == '\\' && !isAtEnd()) {
                    lexeme.append(advance());
                }

                if (c == '\n') {
                    return token(TokenType.UNKNOWN, lexeme.toString(), startLine, startColumn);
                }
            }

            return token(TokenType.UNKNOWN, lexeme.toString(), startLine, startColumn);
        }

        private Token numberToken(char first, int startLine, int startColumn) {
            StringBuilder lexeme = new StringBuilder();
            lexeme.append(first);

            while (Character.isDigit(peek())) {
                lexeme.append(advance());
            }

            if (peek() == '.') {
                lexeme.append(advance());
                if (!Character.isDigit(peek())) {
                    return token(TokenType.UNKNOWN, lexeme.toString(), startLine, startColumn);
                }
                while (Character.isDigit(peek())) {
                    lexeme.append(advance());
                }
            }

            if (peek() == 'e' || peek() == 'E') {
                lexeme.append(advance());
                if (peek() == '+' || peek() == '-') {
                    lexeme.append(advance());
                }
                if (!Character.isDigit(peek())) {
                    return token(TokenType.UNKNOWN, lexeme.toString(), startLine, startColumn);
                }
                while (Character.isDigit(peek())) {
                    lexeme.append(advance());
                }
            }

            return token(TokenType.NUMBER, lexeme.toString(), startLine, startColumn);
        }

        private Token wordToken(char first, int startLine, int startColumn) {
            StringBuilder lexeme = new StringBuilder();
            lexeme.append(first);

            while (Character.isLetter(peek())) {
                lexeme.append(advance());
            }

            String value = lexeme.toString();
            if (value.equals("true") || value.equals("TRUE")) {
                return token(TokenType.TRUE, value, startLine, startColumn);
            }
            if (value.equals("false") || value.equals("FALSE")) {
                return token(TokenType.FALSE, value, startLine, startColumn);
            }
            if (value.equals("null") || value.equals("NULL")) {
                return token(TokenType.NULL, value, startLine, startColumn);
            }

            return token(TokenType.UNKNOWN, value, startLine, startColumn);
        }
    }

    static class Parser {
        private final List<Token> tokens;
        private final List<String> errors = new ArrayList<>();
        private int current = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        boolean parse() {
            parseJson();
            return errors.isEmpty();
        }

        List<String> errors() {
            return errors;
        }

        private void parseJson() {
            parseElement(EnumSet.of(TokenType.EOF));
            if (!check(TokenType.EOF)) {
                error("contenido extra despues del elemento principal", peek());
                synchronize(EnumSet.of(TokenType.EOF));
            }
        }

        private void parseElement(Set<TokenType> sync) {
            if (check(TokenType.L_BRACE)) {
                parseObject(sync);
                return;
            }
            if (check(TokenType.L_BRACKET)) {
                parseArray(sync);
                return;
            }

            error("se esperaba un element: object o array", peek());
            synchronize(sync);
        }

        private void parseArray(Set<TokenType> sync) {
            consume(TokenType.L_BRACKET, "inicio de array invalido", sync);

            if (match(TokenType.R_BRACKET)) {
                return;
            }

            parseElementList(with(sync, TokenType.R_BRACKET));
            consume(TokenType.R_BRACKET, "fin de array invalido", sync);
        }

        private void parseElementList(Set<TokenType> sync) {
            parseElement(with(with(sync, TokenType.COMMA), TokenType.R_BRACKET));

            while (!isAtEnd() && !check(TokenType.R_BRACKET)) {
                if (sync.contains(peek().type) && !check(TokenType.COMMA)) {
                    return;
                }

                if (match(TokenType.COMMA)) {
                    if (check(TokenType.R_BRACKET) || check(TokenType.EOF)) {
                        error("se esperaba un element despues de la coma", previous());
                        return;
                    }
                    parseElement(with(with(sync, TokenType.COMMA), TokenType.R_BRACKET));
                    continue;
                }

                if (isElementStart(peek().type)) {
                    error("falta COMA entre elementos del array", peek());
                    parseElement(with(with(sync, TokenType.COMMA), TokenType.R_BRACKET));
                    continue;
                }

                error("token inesperado en element-list", peek());
                int before = current;
                synchronize(with(with(sync, TokenType.COMMA), TokenType.R_BRACKET));
                if (current == before) {
                    return;
                }
            }
        }

        private void parseObject(Set<TokenType> sync) {
            consume(TokenType.L_BRACE, "inicio de object invalido", sync);

            if (match(TokenType.R_BRACE)) {
                return;
            }

            parseAttributesList(with(sync, TokenType.R_BRACE));
            consume(TokenType.R_BRACE, "fin de object invalido", sync);
        }

        private void parseAttributesList(Set<TokenType> sync) {
            parseAttribute(with(with(sync, TokenType.COMMA), TokenType.R_BRACE));

            while (!isAtEnd() && !check(TokenType.R_BRACE)) {
                if (sync.contains(peek().type) && !check(TokenType.COMMA)) {
                    return;
                }

                if (match(TokenType.COMMA)) {
                    if (check(TokenType.R_BRACE) || check(TokenType.EOF)) {
                        error("se esperaba un attribute despues de la coma", previous());
                        return;
                    }
                    parseAttribute(with(with(sync, TokenType.COMMA), TokenType.R_BRACE));
                    continue;
                }

                if (check(TokenType.STRING)) {
                    error("falta COMA entre atributos del object", peek());
                    parseAttribute(with(with(sync, TokenType.COMMA), TokenType.R_BRACE));
                    continue;
                }

                error("token inesperado en attributes-list", peek());
                int before = current;
                synchronize(with(with(sync, TokenType.COMMA), TokenType.R_BRACE));
                if (current == before) {
                    return;
                }
            }
        }

        private void parseAttribute(Set<TokenType> sync) {
            consume(TokenType.STRING, "attribute-name invalido", with(sync, TokenType.COLON));
            consume(TokenType.COLON, "falta DOS_PUNTOS en attribute", with(sync, TokenType.STRING));
            parseAttributeValue(sync);
        }

        private void parseAttributeValue(Set<TokenType> sync) {
            if (check(TokenType.L_BRACE) || check(TokenType.L_BRACKET)) {
                parseElement(sync);
                return;
            }

            if (match(TokenType.STRING) || match(TokenType.NUMBER) || match(TokenType.TRUE)
                    || match(TokenType.FALSE) || match(TokenType.NULL)) {
                return;
            }

            error("attribute-value invalido", peek());
            synchronize(sync);
        }

        private boolean match(TokenType type) {
            if (!check(type)) {
                return false;
            }
            advance();
            return true;
        }

        private boolean consume(TokenType type, String message, Set<TokenType> sync) {
            if (check(type)) {
                advance();
                return true;
            }

            error(message + "; se esperaba " + tokenName(type), peek());
            if (!sync.contains(peek().type)) {
                synchronize(sync);
            }
            return false;
        }

        private boolean check(TokenType type) {
            return peek().type == type;
        }

        private boolean isAtEnd() {
            return check(TokenType.EOF);
        }

        private Token peek() {
            return tokens.get(current);
        }

        private Token previous() {
            return tokens.get(current - 1);
        }

        private void advance() {
            if (!isAtEnd()) {
                current++;
            }
        }

        private void synchronize(Set<TokenType> sync) {
            while (!isAtEnd() && !sync.contains(peek().type)) {
                advance();
            }
        }

        private Set<TokenType> with(Set<TokenType> sync, TokenType tokenType) {
            EnumSet<TokenType> copy = EnumSet.copyOf(sync);
            copy.add(tokenType);
            return copy;
        }

        private boolean isElementStart(TokenType type) {
            return type == TokenType.L_BRACE || type == TokenType.L_BRACKET;
        }

        private void error(String message, Token token) {
            String found = token.type == TokenType.EOF ? "EOF" : "'" + token.lexeme + "'";
            errors.add("Linea " + token.line + ", columna " + token.column + ": "
                    + message + " (encontrado " + found + ")");
        }
    }

    static String tokenName(TokenType type) {
        switch (type) {
            case L_BRACKET:
                return "L_CORCHETE '['";
            case R_BRACKET:
                return "R_CORCHETE ']'";
            case L_BRACE:
                return "L_LLAVE '{'";
            case R_BRACE:
                return "R_LLAVE '}'";
            case COMMA:
                return "COMA ','";
            case COLON:
                return "DOS_PUNTOS ':'";
            case STRING:
                return "LITERAL_CADENA";
            case NUMBER:
                return "LITERAL_NUM";
            case TRUE:
                return "PR_TRUE";
            case FALSE:
                return "PR_FALSE";
            case NULL:
                return "PR_NULL";
            case EOF:
                return "EOF";
            case UNKNOWN:
            default:
                return "TOKEN_DESCONOCIDO";
        }
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Uso: java Main <archivo_fuente_json>");
            System.exit(2);
        }

        String source;
        try {
            source = Files.readString(Path.of(args[0]));
        } catch (IOException e) {
            System.err.println("No se pudo abrir el archivo: " + args[0]);
            System.exit(2);
            return;
        }

        Lexer lexer = new Lexer(source);
        Parser parser = new Parser(lexer.scanTokens());

        if (parser.parse()) {
            System.out.println("Fuente sintacticamente correcta.");
            return;
        }

        System.out.println("Fuente sintacticamente incorrecta. Errores encontrados:");
        for (String error : parser.errors()) {
            System.out.println("- " + error);
        }
        System.exit(1);
    }
}
