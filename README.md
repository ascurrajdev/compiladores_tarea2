# Tarea 2 - Analisis Sintactico Descendente

Implementacion en Java de un analizador sintactico descendente recursivo para el
JSON simplificado pedido en el enunciado.

## Archivos

- `src/Main.java`: analizador lexico y sintactico.
- `examples/fuente.txt`: fuente correcto de ejemplo.
- `examples/fuente_con_error.txt`: fuente con errores para verificar Panic Mode.

## Compilacion

```bash
javac src/Main.java
```

## Uso

```bash
java -cp src Main examples/fuente.txt
```

Salida esperada para un fuente correcto:

```text
Fuente sintacticamente correcta.
```

Si hay errores, el programa informa la linea y columna del problema, sincroniza
con Panic Mode y continua el analisis para encontrar mas errores.

## Gramatica reconocida

```text
json => element eof
element => object | array
array => [ element-list ] | []
element-list => element (, element)*
object => { attributes-list } | {}
attributes-list => attribute (, attribute)*
attribute => attribute-name : attribute-value
attribute-name => string
attribute-value => element | string | number | true | false | null
```

Los literales `true`, `false` y `null` se aceptan en minusculas o mayusculas,
como indica el enunciado.
