import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;

public class Main {
    public static void main(String[] args) throws Exception {

        // el archivo a analizar se puede pasar por parametro: java Main archivo.java
        // si no se pasa nada, se analiza Ahorcadito.java
        String archivo = "Ahorcadito.java";
        //String archivo = "pruebas/prueba_completa.txt";
        // String archivo = "pruebas/prueba_errores.txt";
        if (args.length > 0) {
            archivo = args[0];
        }

        String codigo = new String(Files.readAllBytes(Paths.get(archivo)), "UTF-8");
        System.out.println("Analizando: " + archivo);
        System.out.println();

        AnalizadorLexico analizador = new AnalizadorLexico(codigo);
        ArrayList<Token> tokens = analizador.analizar();

        System.out.println("===== TOKENS =====");
        for (Token t : tokens) {
            System.out.println(t);
        }

        System.out.println();
        System.out.println("tokens: " + tokens.size());

        // cantidad de tokens de cada tipo
        System.out.println();
        System.out.println("===== CANTIDAD POR TIPO =====");
        ArrayList<String> tipos = new ArrayList<>();
        for (Token t : tokens) {
            if (!tipos.contains(t.getTipo())) {
                tipos.add(t.getTipo());
            }
        }
        for (String tipo : tipos) {
            int cantidad = 0;
            for (Token t : tokens) {
                if (t.getTipo().equals(tipo)) {
                    cantidad++;
                }
            }
            System.out.println(tipo + ": " + cantidad);
        }

        System.out.println();
        System.out.println("===== TABLA DE SIMBOLOS (identificadores) =====");
        int numero = 1;
        for (Token s : analizador.getTablaSimbolos()) {
            System.out.println(numero + ". " + s.getLexema() + "   (aparece por primera vez en la linea " + s.getLinea() + ")");
            numero++;
        }

        System.out.println();
        System.out.println("===== ERRORES LEXICOS =====");
        if (analizador.getErrores().size() == 0) {
            System.out.println("No se encontraron errores lexicos.");
        } else {
            for (String e : analizador.getErrores()) {
                System.out.println(e);
            }
            System.out.println("Se encontraron " + analizador.getErrores().size() + " errores lexicos.");
        }
    }
}
