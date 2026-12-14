
# Lispy


## Programme in Lispy L-Int

Nur Integer, Addition und Subtraktion:

```clojure
42
( + 32 42 23)
(- 20 5 3)   ;; (- (- 20 5) 3)
(+ 2 3) 444  ;; nicht erlaubt!
```

### Konkrete Syntax

Wie sehen die Eingabe-Schnipsel aus?

```ebnf
eform ::= INT | '(' '+' eform eform+ ')' | '(' '-' eform eform+ ')'
INT   ::= [0-9]+

lint  ::= eform EOF
```

(Leerzeichen und Kommentare lassen wir in dieser Form der konkreten Grammatik erstmal weg erstmal - das greifen wir beim Lexer/Parser wieder auf.)

### Abstrakte Syntax

```ebnf
Expr = AddExpr(Expr, Expr) | SubExpr(Expr, Expr) | IntLiteral(Int)
Lint = Expr
```


## Programme in Lispy L-Expr

Zusätzlich **Multiplikation** und **Subtraktion** sowie **unäres Minus**:

```clojure
( * 32 42 23)
(/ 20 5 3)   ;; (/ (/ 20 5) 3)
(* 2 (+ 3 4))
(- 2)
```

### Konkrete Syntax

```ebnf
eform ::= INT | '(' '+' eform eform+ ')' | '(' '-' eform eform+ ')'
INT   ::= [0-9]+
---

eform ::= '(' '*' eform eform+ ')'
        | '(' '/' eform eform+ ')'
        | '(' '-' eform ')'

lexpr ::= eform EOF
```

### Abstrakte Syntax

``` ebnf
Expr  = IntLiteral(Int) | AddExpr(Expr, Expr) | SubExpr(Expr, Expr)
---

Expr  = MulExpr(Expr, Expr) | DivExpr(Expr, Expr)
Lexpr = Expr
```

### Vorrang und Assoziativität: Gestufte Grammatik-Regeln

``` ebnf
expr  ::= expr '*' expr | expr '+' expr | '-' expr | INT
```

``` ebnf
expr  ::= term ('+' term)*
term  ::= atom ('*' atom)*
atom  ::= '-' atom
        | INT
```

### ANTLR Visitor

``` java
public class LispyAstBuilderLexpr extends LispyBaseVisitor<Object> {

    @Override
    public Expr visitLexpr(LexprContext ctx) { return asExpr(visit(ctx.eform())); }

    @Override
    public Expr visitIntLit(IntLitContext ctx) {
        int value = Integer.parseInt(ctx.INT().getText());
        return new IntLiteral(value);
    }

    @Override
    public Expr visitAddExpr(AddExprContext ctx) {
        List<Expr> ops = ctx.eform().stream()
                            .map(this::visit)
                            .map(this::asExpr).toList();
        return ops.stream().reduce(AddExpr::new).orElseThrow();
    }
}
```

### ANTLR Pipeline

``` java
var source = "(+ 1 2)";

var input = CharStreams.fromString(source);
var lexer = new LispyLexer(input);
var tokens = new CommonTokenStream(lexer);

var parser = new LispyParser(tokens);
var tree = parser.lexpr();

var builder = new LispyAstBuilderLexpr();
var ast = builder.visitLexpr(tree);
```


## Programme in Lispy L-Var

Variablen-Deklaration, Blöcke und Variablen-Zugriff

```clojure
(def x : int 10)    ;; Variablen-Deklaration
(+ x 5)             ;; Zugriff auf Variablen

(def y : int)       ;; Defaultwert!


(let ((a : int 2)   ;; Block mit lokalen Variablen a und b
      (b : int 3))
  (+ a b)
  (+ x b))

(+ x b)             ;; b ist hier nicht mehr sichtbar/gültig
```

### Konkrete Syntax

```ebnf
eform  ::= '(' '+' eform eform+ ')' | '(' '-' eform eform+ ')' | INT
INT    ::= [0-9]+
---
eform  ::= '(' '*' eform eform+ ')' | '(' '/' eform eform+ ')' | '(' '-' eform ')'
---

eform  ::= ID
sform  ::= eform
         | '(' 'def' ID ':' type eform? ')'
         | '(' 'let' '(' ltBdg* ')' sform+ ')'
ltBdg  ::= '(' ID ':' type eform? ')'
type   ::= 'int'
ID     ::= [a-zA-Z][a-zA-Z_0-9]*

lvar   ::= sform* EOF
```

### Abstrakte Syntax

```ebnf
Expr = IntLiteral(Int) | AddExpr(Expr, Expr) | SubExpr(Expr, Expr)
---
Expr = MulExpr(Expr, Expr) | DivExpr(Expr, Expr)
---

Expr = VarExpr(String)
Stmt = ExprStmt(Expr) | VarDecl(String, Type, Expr?) | BlockStmt([Stmt])
Type = IntType

Lvar = [Stmt]
```


## Programme in Lispy L-If

Bool, Vergleiche, Kontrollfluss: If/Else, Times

```clojure
(def x : int 10)

(< 4 (+ 2 x))               ;; true
(== 4 (+ 2 x))              ;; false
(== 10 x)                   ;; true

(def y : bool true)
y                           ;; true

(== y true)                 ;; true
(< y true)                  ;; error (Type Checker)
(== y x)                    ;; error (Type Checker)


(if (< 1 x) 1 (else 2))     ;; 1

(if x 1 (else 2))           ;; 1
(if 0 1 (else 2))           ;; 2


(times 3 (i) (+ i x))       ;; 10 11 12
```

### Konkrete Syntax

```ebnf
eform ::= '(' '+' eform eform+ ')' | '(' '-' eform eform+ ')' | INT
INT   ::= [0-9]+
---
eform ::= '(' '*' eform eform+ ')' | '(' '/' eform eform+ ')' | '(' '-' eform ')'
---
eform ::= ID
sform ::= eform
        | '(' 'def' ID ':' type eform? ')'
        | '(' 'let' '(' ltBdg* ')' sform+ ')'
ltBdg ::= '(' ID ':' type eform? ')'
type  ::= 'int'
ID    ::= [a-zA-Z][a-zA-Z_0-9]*
---

eform ::= 'true' | 'false'
eform ::= '(' '<' eform eform ')' | '(' '>' eform eform ')'
        | '(' '==' eform eform ')' | '(' '!=' eform eform ')'
sform ::= '(' 'if' eform sform+ elseb? ')'
        | '(' 'times' eform '(' ID ')'  sform+ ')'
elseb ::= '(' 'else' sform+ ')'
type  ::= 'bool'

lif   ::= sform* EOF
```

### Abstrakte Syntax

```ebnf
Expr = IntLiteral(Int) | AddExpr(Expr, Expr) | SubExpr(Expr, Expr)
---
Expr = MulExpr(Expr, Expr) | DivExpr(Expr, Expr)
---
Expr = VarExpr(String)
Stmt = ExprStmt(Expr) | VarDecl(String, Type, Expr?) | BlockStmt([Stmt])
Type = IntType
---

Expr = BoolLiteral(Bool) | LessThanExpr(Expr, Expr) | GreaterThanExpr(Expr, Expr)
     | EqualsExpr(Expr, Expr) | NotEqualsExpr(Expr, Expr)
Stmt = IfStmt(Expr, BlockStmt([Stmt]), BlockStmt([Stmt]))
     | TimesStmt(Expr, String, BlockStmt([Stmt]))
Type = BoolType

Lif  = [Stmt]
```


## Programme in Lispy L-Fun

Funktionen, Closures, Void

```clojure
(def a : int 10)

(defn bar () : int
    (return 42))

(defn foo ((x:int)) : int
    (+ x x)
    (return (+ x a)))

(defn wuppie ((x:int) (y:int 42)) : int
    (return (+ x y)))

(print (bar))           ;; 42
(print (foo 1))         ;; 11
(print (wuppie 1))      ;; 43
```

```clojure
(def x : int 10)

(defn foo () : int
    (return (+ x 1)))               ;; global x


(defn bar () : int
    (def x : int 100)
    (return (+ x 1)))               ;; local x (shadowing global x)


(defn wuppie ((x:int)) : int        ;; parameter x (shadowing global x)
    (def x : int 100)
    (return (+ x 1)))               ;; local x (shadowing local x)

(print (wuppie 3))                  ;; 101
```

```clojure
(defn fact ((n : int)) : int
    (if (== n 0)
        (return 1)
        (else (return (* n (fact (- n 1)))))))


(fact 3)        ;; 6


(defn countdown ((n:int)) : void
    (if (< n 1)
        (print 42)
        (else
            (print n)
            (countdown (- n 1)))))

(countdown 5)   ;; 5 4 3 2 1 42
```

```clojure
(defn foo ((n : int)) : int
  (if (== n 0)
    (return 0)
    (else (return (bar (- n 1))))))

(defn bar ((n : int)) : int
  (if (== n 0)
    (return 1)
    (else (return (foo (- n 1))))))


(foo 4)         ;; (bar 3) -> (foo 2) -> (bar 1) -> (foo 0) -> 0
```

```clojure
(defn makeAdder ((n:int)) : ((int) -> int)
    (defn add ((x:int)) : int
        (return (+ n x)))
    (return add))


(def addFive : ((int) -> int) (makeAdder 5))

(addFive 3)         ;; 8

(makeAdder 5)       ;; ((int) -> int)
((makeAdder 5) 3)   ;; 8
```

### Konkrete Syntax

```ebnf
eform ::= '(' '+' eform eform+ ')' | '(' '-' eform eform+ ')' | INT
INT   ::= [0-9]+
---
eform ::= '(' '*' eform eform+ ')' | '(' '/' eform eform+ ')' | '(' '-' eform ')'
---
eform ::= ID
sform ::= eform
        | '(' 'def' ID ':' type eform? ')'
        | '(' 'let' '(' ltBdg* ')' sform+ ')'
ltBdg ::= '(' ID ':' type eform? ')'
type  ::= 'int'
ID    ::= [a-zA-Z][a-zA-Z_0-9]*
---
eform ::= 'true' | 'false'
eform ::= '(' '<' eform eform ')' | '(' '>' eform eform ')'
        | '(' '==' eform eform ')' | '(' '!=' eform eform ')'
sform ::= '(' 'if' eform sform+ elseb? ')'
        | '(' 'times' eform '(' ID ')'  sform+ ')'
elseb ::= '(' 'else' sform+ ')'
type  ::= 'bool'
---

eform ::= '(' eform eform* ')'
sform ::= '(' 'defn' ID '(' param* ')' ':' type sform+ ')'
        | '(' 'return' eform ')'
param ::= '(' ID ':' type eform? ')'
type  ::= 'void' | '(' '(' type* ')' '->' type ')'

lfun  ::= sform* EOF
```

### Abstrakte Syntax

```ebnf
Expr  = IntLiteral(Int) | AddExpr(Expr, Expr) | SubExpr(Expr, Expr)
---
Expr  = MulExpr(Expr, Expr) | DivExpr(Expr, Expr)
---
Expr  = VarExpr(String)
Stmt  = ExprStmt(Expr) | VarDecl(String, Type, Expr?) | BlockStmt([Stmt])
Type  = IntType
---
Expr  = BoolLiteral(Bool) | LessThanExpr(Expr, Expr) | GreaterThanExpr(Expr, Expr)
      | EqualsExpr(Expr, Expr) | NotEqualsExpr(Expr, Expr)
Stmt  = IfStmt(Expr, BlockStmt([Stmt]), BlockStmt([Stmt])) | TimesStmt(Expr, String, BlockStmt([Stmt]))
Type  = BoolType
---

Expr  = CallExpr(Expr, [Expr])
Stmt  = ReturnStmt(Expr) | FunDecl(String, Type, [VarDecl], BlockStmt([Stmt]))
Type  = VoidType | FunType([Type], Type)

Lfun  = [Stmt]
```
