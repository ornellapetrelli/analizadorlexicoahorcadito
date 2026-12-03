import java.util.ArrayList;

public class AnalizadorLexico {
    private String texto;
    private int posicion;

    // posicion actual dentro del texto (para informar donde esta cada token o error)
    private int linea;
    private int columna;

    // linea y columna donde empieza el token que se esta leyendo
    private int lineaInicio;
    private int columnaInicio;

    // lista de mensajes de error lexico
    private ArrayList<String> errores; 

    // tabla de simbolos: guarda la primera aparicion de cada identificador
    private ArrayList<Token> tablaSimbolos;


// todas las palabras reservadas de Java (true, false y null son literales, pero tampoco se pueden usar como nombres)
private static final String[] RESERVADAS = {
        "abstract", "assert", "boolean", "break", "byte", "case", "catch",
        "char", "class", "const", "continue", "default", "do", "double",
        "else", "enum", "extends", "final", "finally", "float", "for",
        "goto", "if", "implements", "import", "instanceof", "int",
        "interface", "long", "native", "new", "package", "private",
        "protected", "public", "return", "short", "static", "strictfp",
        "super", "switch", "synchronized", "this", "throw", "throws",
        "transient", "try", "void", "volatile", "while",
        "true", "false", "null"
 };

    public AnalizadorLexico(String texto){
        this.texto = texto;
        this.posicion = 0;
        this.linea = 1;
        this.columna = 1;
        this.errores = new ArrayList<>();
        this.tablaSimbolos = new ArrayList<>();
    }

    public ArrayList<String> getErrores(){
        return errores;
    }

    public ArrayList<Token> getTablaSimbolos(){
        return tablaSimbolos;
    }

    // avanza un caracter y actualiza la linea y la columna
    private void avanzar(){
        if (texto.charAt(posicion) == '\n') {
            linea++;
            columna = 1;
        } else {
            columna++;
        }
        posicion++;
    }

    // devuelve el caracter que sigue al actual (o 0 si no hay mas texto)
    private char siguiente(){
        if (posicion + 1 < texto.length()) {
            return texto.charAt(posicion + 1);
        }
        return 0;
    }

    // crea un token con la linea y columna donde empezo
    private Token crearToken(String tipo, String lexema){
        return new Token(tipo, lexema, lineaInicio, columnaInicio);
    }

    // guarda un mensaje de error lexico y devuelve el token ERROR
    private Token crearError(String lexema, String mensaje){
        errores.add("Error lexico en linea " + lineaInicio + ", columna " + columnaInicio + ": " + mensaje);
        return crearToken("ERROR", lexema);
    }

      private boolean esReservada(String lexema) {
        for (String r : RESERVADAS) {
            if (r.equals(lexema)) {
                return true;
            }
        }
        return false;
    }

    // agrega el identificador a la tabla de simbolos si todavia no estaba
    private void agregarSimbolo(Token t){
        for (Token s : tablaSimbolos) {
            if (s.getLexema().equals(t.getLexema())) {
                return;
            }
        }
        tablaSimbolos.add(t);
    }

    // numeros enteros (123) y decimales (3.14)
    public Token leerNumero(){

        int inicio = posicion;
        while (posicion < texto.length() && Character.isDigit(texto.charAt(posicion))) {
            avanzar();
        }

        // si hay un punto seguido de un digito, es un numero decimal
        if (posicion < texto.length() && texto.charAt(posicion) == '.' && Character.isDigit(siguiente())) {
            avanzar();
            while (posicion < texto.length() && Character.isDigit(texto.charAt(posicion))) {
                avanzar();
            }
            return crearToken("NUMERO_DECIMAL", texto.substring(inicio, posicion));
        }

        return crearToken("NUMERO_ENTERO", texto.substring(inicio, posicion));

    }

public Token error() {
        String lexema = String.valueOf(texto.charAt(posicion));
        avanzar();
        return crearError(lexema, "caracter '" + lexema + "' no reconocido");
}

        public Token leerIdentificador(){

        int inicio = posicion;
        // en Java un identificador puede tener letras, digitos, _ y $
        while (posicion < texto.length() && (Character.isLetterOrDigit(texto.charAt(posicion)) || texto.charAt(posicion) == '_' || texto.charAt(posicion) == '$')) {
            avanzar();
        }
           String lexema = texto.substring(inicio, posicion);
        if (esReservada(lexema)) {
           return crearToken("PALABRA_RESERVADA", lexema);
            }
        Token t = crearToken("IDENTIFICADOR", lexema);
        agregarSimbolo(t);
        return t;    }

public Token leerDelimitador() {
    String lexema = String.valueOf(texto.charAt(posicion));
    avanzar();
    return crearToken("DELIMITADOR", lexema);
}


public Token leerOperador() {
        int inicio = posicion;
        char primero = texto.charAt(posicion);
        avanzar();

        if (posicion < texto.length()) {
            char siguiente = texto.charAt(posicion);

            if (primero == '+' && (siguiente == '+' || siguiente == '=')) {
            avanzar();
            } else if (primero == '-' && (siguiente == '-' || siguiente == '=')) {
        avanzar();
      } else if ((primero == '*' || primero == '/' || primero == '%') && siguiente == '=') {
          avanzar();
      } else if ((primero == '=' || primero == '<' || primero == '>' || primero == '!') && siguiente == '=') {
          avanzar();
            } else if (primero == '&' && siguiente == '&') {
                avanzar();
            } else if (primero == '|' && siguiente == '|') {
             avanzar();
            }
        }
        String lexema = texto.substring(inicio, posicion);
        return crearToken(tipoOperador(lexema), lexema);
    }

// decide que clase de operador es segun el lexema
private String tipoOperador(String op) {
    if (op.equals("+") || op.equals("-") || op.equals("*") || op.equals("/") || op.equals("%")
            || op.equals("++") || op.equals("--")) {
        return "OP_ARITMETICO";
    }
    if (op.equals("==") || op.equals("!=") || op.equals("<") || op.equals(">")
            || op.equals("<=") || op.equals(">=")) {
        return "OP_RELACIONAL";
    }
    if (op.equals("&&") || op.equals("||") || op.equals("!") || op.equals("&") || op.equals("|")) {
        return "OP_LOGICO";
    }
    if (op.equals("?")) {
        return "OP_TERNARIO";
    }
    // =, +=, -=, *=, /=, %=
    return "OP_ASIGNACION";
}

public Token leerCadena() {
    int inicio = posicion;
    avanzar();   // comilla de apertura
    // una cadena termina en la comilla de cierre; si llega un salto de linea quedo sin cerrar
    while (posicion < texto.length() && texto.charAt(posicion) != '"' && texto.charAt(posicion) != '\n') {
        if (texto.charAt(posicion) == '\\' && posicion + 1 < texto.length()) {
            avanzar();   // la barra invertida
        }
        avanzar();
    }

    if (posicion < texto.length() && texto.charAt(posicion) == '"') {
        avanzar();   // comilla de cierre
        return crearToken("CADENA", texto.substring(inicio, posicion));
    }
    return crearError(texto.substring(inicio, posicion), "cadena sin cerrar");
}


public Token leerCaracter() {
    int inicio = posicion;
    avanzar();   // comilla de apertura

    if (posicion < texto.length() && texto.charAt(posicion) != '\'' && texto.charAt(posicion) != '\n') {
        if (texto.charAt(posicion) == '\\' && posicion + 1 < texto.length()) {
            avanzar();   // la barra invertida de un escape como '\n'
        }
        avanzar();   // el caracter

        if (posicion < texto.length() && texto.charAt(posicion) == '\'') {
            avanzar();   // comilla de cierre
            return crearToken("CARACTER", texto.substring(inicio, posicion));
        }
    }

    // caracter mal formado (por ejemplo 'ab'): si mas adelante en la misma linea hay
    // una comilla de cierre, se toma todo hasta ahi como un solo error
    int fin = posicion;
    while (fin < texto.length() && texto.charAt(fin) != '\'' && texto.charAt(fin) != '\n') {
        fin++;
    }
    if (fin < texto.length() && texto.charAt(fin) == '\'') {
        while (posicion <= fin) {
            avanzar();
        }
    }
    return crearError(texto.substring(inicio, posicion), "caracter mal formado");
         }

// comentario de una linea: // ... hasta el fin de linea
public void saltarComentarioLinea() {
    while (posicion < texto.length() && texto.charAt(posicion) != '\n') {
        avanzar();
    }
}

// comentario de varias lineas: /* ... */
public void saltarComentarioBloque() {
    avanzar();   // la barra
    avanzar();   // el asterisco
    while (posicion < texto.length()) {
        if (texto.charAt(posicion) == '*' && siguiente() == '/') {
            avanzar();
            avanzar();
            return;
        }
        avanzar();
    }
    errores.add("Error lexico en linea " + lineaInicio + ", columna " + columnaInicio + ": comentario sin cerrar");
}


    public ArrayList<Token> analizar() {
    ArrayList<Token> tokens = new ArrayList<>();
    while (posicion < texto.length()) {

        char c = texto.charAt(posicion);
        lineaInicio = linea;
        columnaInicio = columna;

        if (Character.isWhitespace(c)) {
            avanzar();
        } else if (c == '/' && siguiente() == '/') {
            saltarComentarioLinea();
        } else if (c == '/' && siguiente() == '*') {
            saltarComentarioBloque();
        } else if (Character.isDigit(c)) {
                        tokens.add(leerNumero());

        } else if (Character.isLetter(c) || c == '_' || c == '$') {
    tokens.add(leerIdentificador());
        } else if (c == '"') {
    tokens.add(leerCadena());
        } else if (c == '\'') {
    tokens.add(leerCaracter());
        } else if ("(){}[];,.:@".indexOf(c) != -1) {   
    tokens.add(leerDelimitador());
        } else if ("=<>+-!*/%&|?".indexOf(c) != -1) {  
    tokens.add(leerOperador());
      } else {
    tokens.add(error());
}
    }

    return tokens;

}
}
