package lispy;

import java.util.*;
import java.util.function.Predicate;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

//region Common

// ---------------------------
// Token
// ---------------------------
enum TokenKind {
  PLUS,
  MINUS,
  STAR,
  SLASH,
  LPAREN,
  RPAREN,
  INT,
  EOF
}
record Token(TokenKind kind, String lexeme) {}

// ---------------------------
// Lexer
// ---------------------------
class LexerLispy {
  String source;
  int current;

  public List<Token> scan(String input) {
    source = input;
    current = 0;

    List<Token> result = new ArrayList<>();

    do result.add(nextToken());
    while (result.getLast().kind() != TokenKind.EOF);

    return result;
  }

  private Token nextToken() {
    skipIrrelevant();

    if (!isAtEnd()) {
      char c = advance();

      if (Character.isDigit(c)) {
        String lex = c + readWhile(Character::isDigit);
        return new Token(TokenKind.INT, lex);
      }

      return switch (c) {
        case '(' -> new Token(TokenKind.LPAREN, "(");
        case ')' -> new Token(TokenKind.RPAREN, ")");
        case '+' -> new Token(TokenKind.PLUS, "+");
        case '-' -> new Token(TokenKind.MINUS, "-");
        case '*' -> new Token(TokenKind.STAR, "*");
        case '/' -> new Token(TokenKind.SLASH, "/");
        default -> throw new RuntimeException("unexpected char: " + c);
      };
    }

    return new Token(TokenKind.EOF, "<EOF>");
  }

  // internal plumbing
  protected boolean isAtEnd() {
    return current >= source.length();
  }

  protected char peek() {
    return peek(0);
  }

  protected char peek(int la) {
    if (la < 0 || current + la >= source.length()) return '\0';
    return source.charAt(current + la);
  }

  protected char advance() {
    return isAtEnd() ? '\0' : source.charAt(current++);
  }

  protected void skipIrrelevant() {
    while (!isAtEnd()) {
      switch (peek()) {
        case ' ', '\t', '\n', '\r' -> readWhile(Character::isWhitespace);
        case ';' -> {
          if (peek(1) == ';') readWhile(ch -> ch != '\n' && ch != '\r');
          else return;
        }
        default -> {
          return;
        }
      }
    }
  } // Homework

  protected String readWhile(Predicate<Character> pred) {
    StringBuilder sb = new StringBuilder();
    while (!isAtEnd() && pred.test(peek())) sb.append(advance());
    return sb.toString();
  }
}

// ---------------------------
// Parser
// ---------------------------
class RdParserLispy {
  List<Token> tokens;
  int current;

  public Expr parse(List<Token> input) {
    tokens = input;
    current = 0;

    Expr result = parseEform();
    match(TokenKind.EOF);

    return result;
  }

  private Expr parseEform() {
    if (check(TokenKind.INT)) return parseAtom();

    if (check(TokenKind.LPAREN)) {
      if (peek(1).kind() == TokenKind.PLUS) return parseAdd();
      if (peek(1).kind() == TokenKind.MINUS) {} // TODO
      if (peek(1).kind() == TokenKind.STAR) return parseMul();
      if (peek(1).kind() == TokenKind.SLASH) {} // TODO
    }

    throw new RuntimeException("unexpected token: " + peek());
  }

  // [0-9]+
  private Expr parseAtom() {
    Token t = match(TokenKind.INT);
    return new IntLiteral(Integer.parseInt(t.lexeme()));
  }

  // '(' '+' expr expr+ ')'
  private Expr parseAdd() {
    advance(); // match(TokenKind.LPAREN);
    advance(); // match(TokenKind.PLUS);

    List<Expr> ops = new ArrayList<>();
    ops.add(parseEform()); // first
    ops.add(parseEform()); // second
    while (!check(TokenKind.RPAREN)) ops.add(parseEform());

    advance(); // match(TokenKind.RPAREN);

    return ops.stream().reduce(AddExpr::new).orElseThrow();
  }

  // '(' '*' eform eform+ ')'
  private Expr parseMul() {
    match(TokenKind.LPAREN);
    match(TokenKind.STAR);

    List<Expr> ops = new ArrayList<>();
    ops.add(parseEform()); // first
    ops.add(parseEform()); // second
    while (!check(TokenKind.RPAREN)) ops.add(parseEform());

    match(TokenKind.RPAREN);

    return ops.stream().reduce(MulExpr::new).orElseThrow();
  }

  // internal plumbing
  protected boolean isAtEnd() {
    return peek().kind() == TokenKind.EOF;
  }

  protected Token peek() {
    return peek(0);
  }

  protected Token peek(int la) {
    if (la < 0 || current + la >= tokens.size()) return tokens.getLast(); // EOF
    return tokens.get(current + la);
  }

  protected Token advance() {
    return isAtEnd() ? tokens.getLast() : tokens.get(current++);
  }

  protected boolean check(TokenKind... expected) {
    return Arrays.stream(expected).anyMatch(e -> e == peek().kind());
  }

  protected Token match(TokenKind... expected) {
    if (check(expected)) return advance();
    throw new RuntimeException("unexpected token: " + peek());
  }
}
//endregion

//region L-Int

// ---------------------------
// AST
// ---------------------------
interface Expr {}

record IntLiteral(int val) implements Expr {}
record AddExpr(Expr lhs, Expr rhs) implements Expr {}
record SubExpr(Expr lhs, Expr rhs) implements Expr {}

record MulExpr(Expr lhs, Expr rhs) implements Expr {}
record DivExpr(Expr lhs, Expr rhs) implements Expr {}

// ---------------------------
// Runtime
// ---------------------------
interface Value {}
record IntVal(int v) implements Value {}

class InterpreterLint {
  public Value eval(Expr expr) {
    return switch (expr) {
      case IntLiteral(var val) -> new IntVal(val);

      case AddExpr(var lhs, var rhs) -> {
        int a = asInt(eval(lhs));
        int b = asInt(eval(rhs));
        yield new IntVal(a + b);
      }

      // TODO: SubExpr

      default -> throw new RuntimeException("unexpected value: " + expr);
    };
  }

  protected int asInt(Value v) {
    if (v instanceof IntVal(var val)) return val;
    throw new RuntimeException("number expected");
  }
}
//endregion

//region L-Expr

// ---------------------------
// AST-Builder
// ---------------------------
class LispyLexprAstBuilder extends LispyBaseVisitor<Object> {
    public Expr visitLexpr(LispyParser.LexprContext ctx) {
        return asExpr(visit(ctx.eform()));
    }

    @Override
    public Expr visitMulExpr(LispyParser.MulExprContext ctx) {
        return ctx.eform().stream()
            .map(this::visit)
            .map(this::asExpr)
            .reduce(MulExpr::new)
            .orElseThrow();
    }

    @Override
    public Expr visitAddExpr(LispyParser.AddExprContext ctx) {
        return ctx.eform().stream()
            .map(this::visit)
            .map(this::asExpr)
            .reduce(AddExpr::new)
            .orElseThrow();
    }

    @Override
    public Expr visitNumberExpr(LispyParser.NumberExprContext ctx) {
        return new IntLiteral(Integer.parseInt(ctx.INT().getText()));
    }

    protected Expr asExpr(Object o) {
        if (o instanceof Expr v) return v;
        throw new RuntimeException("expected expr, got " + o);
    }
}

// ---------------------------
// Runtime
// ---------------------------
class InterpreterLexpr extends InterpreterLint {
  @Override
  public Value eval(Expr expr) {
    return switch (expr) {
      case MulExpr(Expr lhs, Expr rhs) -> {
        int a = asInt(eval(lhs));
        int b = asInt(eval(rhs));
        yield new IntVal(a * b);
      }
      // TODO DivExpr

      default -> super.eval(expr);
    };
  }
}
//endregion

//region L-Var

// ---------------------------
// AST
// ---------------------------
record VarExpr(String name) implements Expr {}

interface Stmt {}
record VarDecl(String name, Type type, Optional<Expr> init) implements Stmt {}
record ExprStmt(Expr expr) implements Stmt {}
record BlockStmt(List<Stmt> stmts) implements Stmt {}

interface Type { String name(); }
enum BuiltinType implements Type { INT }

// ---------------------------
// AST-Builder
// ---------------------------
class LispyLvarAstBuilder extends LispyLexprAstBuilder {

  @Override
  public List<Stmt> visitLvar(LispyParser.LvarContext ctx) {
    return ctx.sform().stream().map(this::visit).map(this::asStmt).toList();
  }

  // ---------------------------
  // Expressions
  // ---------------------------

  @Override
  public Expr visitVarExpr(LispyParser.VarExprContext ctx) {
    return new VarExpr(ctx.ID().getText());
  }

  // ---------------------------
  // Statements
  // ---------------------------

  @Override
  public Stmt visitExprStmt(LispyParser.ExprStmtContext ctx) {
    Expr expr = asExpr(visit(ctx.eform()));
    return new ExprStmt(expr);
  }

  // (def x : int initExpr?)
  @Override
  public Stmt visitVarDecl(LispyParser.VarDeclContext ctx) {
    return asStmt(visit(ctx.binding()));
  }

  // (let ((a : int 1) (b : int 2)) body...)
  // (let () body...)
  @Override
  public Stmt visitLetStmt(LispyParser.LetStmtContext ctx) {
    List<Stmt> stmts = new ArrayList<>();

    ctx.letBinding().stream().map(this::visit).map(this::asStmt).forEach(stmts::add);
    ctx.sform().stream().map(this::visit).map(this::asStmt).forEach(stmts::add);

    return new BlockStmt(stmts);
  }

  // (x : int)
  // (x : int 42)
  @Override
  public Stmt visitLetBinding(LispyParser.LetBindingContext ctx) {
    return asStmt(visit(ctx.binding()));
  }

  // x : int
  // x : int 42
  @Override
  public Stmt visitBinding(LispyParser.BindingContext b) {
    String name = b.ID().getText();
    Type type = typeFrom(b.type().getText());

    Optional<Expr> init = Optional.empty();
    if (b.eform() != null) init = Optional.of(asExpr(visit(b.eform())));

    return new VarDecl(name, type, init);
  }

  // ---------------------------
  // Types
  // ---------------------------

  @Override
  public Type visitType(LispyParser.TypeContext ctx) {
    return typeFrom(ctx.getText());
  }

  // ---------------------------
  // Helpers
  // ---------------------------

  protected Stmt asStmt(Object o) {
    if (o instanceof Stmt s) return s;
    if (o instanceof Expr e) return new ExprStmt(e);
    throw new RuntimeException("statement or expression expected, got: " + o);
  }

  protected Type typeFrom(String s) {
    return switch (s) {
      case "int" -> BuiltinType.INT;
      default -> throw new RuntimeException("unexpected type string");
    };
  }
}

// ---------------------------
// Semantische Analyse
// ---------------------------
record Scope(Scope parent, Map<String, Stmt> symbols) {
  public Scope() { this(null); }
  public Scope(Scope enclosing) { this(enclosing, new HashMap<>()); }

  // === basic functions ===
  public void bind(String name, Stmt symbol) {
    if (symbols.containsKey(name)) throw new RuntimeException("name already defined");
    symbols.put(name, symbol);
  }

  public Resolution resolve(String name) {
    return resolve(name, 0);
  }

  // === helper ===
  private Resolution resolve(String name, int depth) {
    if (symbols.containsKey(name)) return new Resolution(symbols.get(name), depth);
    if (parent != null) return parent.resolve(name, depth + 1);
    throw new RuntimeException("undefined name");
  }
}

record Resolution(Stmt decl, int depth) {}

class SemaInfo {
  public Scope globalScope = new Scope();
  public Map<Stmt, Scope> symbols = new IdentityHashMap<>();
  public Map<Expr, Resolution> decls = new IdentityHashMap<>();
  public Env globalEnv = new Env();
}

class NameResolverLvar {
  protected SemaInfo sema;
  protected Scope scope;

  /** entry point */
  public SemaInfo resolve(List<Stmt> stmts, SemaInfo semaInfo) {
    sema = semaInfo;
    scope = sema.globalScope;

    stmts.forEach(this::resolve);
    return sema;
  }

  // === Traversal ===

  protected void resolve(Stmt stmt) {
    sema.symbols.put(stmt, scope);

    switch (stmt) {
      // === L_Var ===
      case ExprStmt(var e) -> resolve(e);

      case VarDecl(var name, Type type, var init) -> {
        init.ifPresent(this::resolve); // resolve rhs first: init can't contain current variable
        resolve(type);
        scope.bind(name, stmt);
      }

      case BlockStmt(var s) -> {
        beginScope();
        s.forEach(this::resolve);
        endScope();
      }

      default -> throw new RuntimeException("unexpected statement");
    }
  }

  protected void resolve(Expr expr) {
    switch (expr) {
      // === L_Int ===
      case IntLiteral _ -> {} // nothing to do
      case AddExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);

      // === L_Expr ===
      case MulExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);

      // === L_Var ===
      case VarExpr e -> {
        var res = scope.resolve(e.name());
        sema.decls.put(e, res);
      }

      default -> throw new RuntimeException("unexpected expression");
    }
  }

  protected void resolve(Type type) {} // nothing to do here

  // === Helper ===

  protected void beginScope() {
    scope = new Scope(scope);
  }

  protected void endScope() {
    if (scope.parent() == null) throw new RuntimeException("no parent scope available");
    scope = scope.parent();
  }
}

// ---------------------------
// Runtime
// ---------------------------
record Env(Env parent, Map<String, Value> values) {
  public Env() { this(null); }
  public Env(Env parent) { this(parent, new HashMap<>()); }

  // === basic functions ===
  public void define(String name, Value value) {
    values.put(name, value);
  }

  public Value get(String name, int depth) {
    Env env = envAtDepth(depth);
    return env.values.get(name);
  }

  // === helper ===
  private Env envAtDepth(int depth) {
    return (depth == 0) ? this : parent.envAtDepth(depth - 1);
  }
}

class InterpreterLvar extends InterpreterLexpr {
  protected SemaInfo sema;
  protected Env env;
  protected Value last;

  /** entry point */
  public Value interpret(List<Stmt> stmts, SemaInfo semaInfo) {
    sema = semaInfo;
    env = sema.globalEnv;
    last = null;

    stmts.forEach(this::exec);
    return last;
  }

  // === Traversal ===

  public void exec(Stmt stmt) {
    switch (stmt) {
      case ExprStmt(var expr) -> last = eval(expr);

      case VarDecl(var name, var type, var init) -> {
        Value i = init.map(this::eval).orElseGet(() -> defaultFor(type));
        env.define(name, i);
      }

      case BlockStmt(var s) -> {
        env = new Env(env);
        s.forEach(this::exec);
        env = env.parent();
      }

      default -> throw new RuntimeException("unexpected statement");
    }
  }

  @Override
  public Value eval(Expr expr) {
    return switch (expr) {
      case VarExpr v -> {
        int depth = sema.decls.get(v).depth();
        yield env.get(v.name(), depth);
      }

      default -> super.eval(expr);
    };
  }

  // === Helper ===

  /** default values */
  public Value defaultFor(Type t) {
    if (t == BuiltinType.INT) return new IntVal(0);
    throw new RuntimeException("(internal error) unsupported type");
  }
}
//endregion

//region Starter

public class Demo {
  static void main() {
    String source = """
    (def x : int 10)    ;; Variablen-Deklaration
    (+ x 5)             ;; Zugriff auf Variablen

    (def y : int)       ;; Defaultwert!


    (let ((a : int 2)   ;; Block mit lokalen Variablen a und b
          (b : int 3))
      (+ a b)
      (+ x b))

    (+ x b)             ;; b ist hier nicht mehr sichtbar/gültig
    """;

    List<Stmt> ast = antlrParsing(source);

    SemaInfo sema = new SemaInfo();
    new NameResolverLvar().resolve(ast, sema);

    var interpreter = new InterpreterLvar();
    Value val = interpreter.interpret(ast, sema);

    IO.println(val);
  }

  static List<Stmt> antlrParsing(String source) {
    var input = CharStreams.fromString(source);
    var lexer = new LispyLexer(input);
    var tokens = new CommonTokenStream(lexer);

    var parser = new LispyParser(tokens);
    var parsetree = parser.lvar();

    var builder = new LispyLvarAstBuilder();
    var ast = builder.visitLvar(parsetree);

    return ast;
  }
}
//endregion
