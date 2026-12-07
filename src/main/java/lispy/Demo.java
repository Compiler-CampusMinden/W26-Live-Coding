package lispy;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

//region Common

// ---------------------------
// LispyToken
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
record LispyToken(TokenKind kind, String lexeme) {}

// ---------------------------
// Lexer
// ---------------------------
class LexerLispy {
  String source;
  int current;

  public List<LispyToken> scan(String input) {
    source = input;
    current = 0;

    List<LispyToken> result = new ArrayList<>();

    do result.add(nextToken());
    while (result.getLast().kind() != TokenKind.EOF);

    return result;
  }

  private LispyToken nextToken() {
    skipIrrelevant();

    if (!isAtEnd()) {
      char c = advance();

      if (Character.isDigit(c)) {
        String lex = c + readWhile(Character::isDigit);
        return new LispyToken(TokenKind.INT, lex);
      }

      return switch (c) {
        case '(' -> new LispyToken(TokenKind.LPAREN, "(");
        case ')' -> new LispyToken(TokenKind.RPAREN, ")");
        case '+' -> new LispyToken(TokenKind.PLUS, "+");
        case '-' -> new LispyToken(TokenKind.MINUS, "-");
        case '*' -> new LispyToken(TokenKind.STAR, "*");
        case '/' -> new LispyToken(TokenKind.SLASH, "/");
        default -> throw new RuntimeException("unexpected char");
      };
    }

    return new LispyToken(TokenKind.EOF, "<EOF>");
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
  List<LispyToken> tokens;
  int current;

  public Expr parse(List<LispyToken> input) {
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

    throw new RuntimeException("unexpected token");
  }

  // [0-9]+
  private Expr parseAtom() {
    LispyToken t = match(TokenKind.INT);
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

  protected LispyToken peek() {
    return peek(0);
  }

  protected LispyToken peek(int la) {
    if (la < 0 || current + la >= tokens.size()) return tokens.getLast(); // EOF
    return tokens.get(current + la);
  }

  protected LispyToken advance() {
    return isAtEnd() ? tokens.getLast() : tokens.get(current++);
  }

  protected boolean check(TokenKind... expected) {
    return Arrays.stream(expected).anyMatch(e -> e == peek().kind());
  }

  protected LispyToken match(TokenKind... expected) {
    if (check(expected)) return advance();
    throw new RuntimeException("unexpected token");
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

      default -> throw new RuntimeException("unexpected value");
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
        throw new RuntimeException("expected expr");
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
record VarDecl(String name, Type type, Optional<Expr> init) implements Stmt {
    public VarDecl(String name, Type type) {
        this(name, type, Optional.empty());
    }
    public VarDecl(String name, Type type, Expr init) {
        this(name, type, Optional.of(init));
    }
}

record ExprStmt(Expr expr) implements Stmt {}
record BlockStmt(List<Stmt> stmts) implements Stmt {}

interface Type { String name(); }
enum BuiltinType implements Type { INT, BOOL }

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
    throw new RuntimeException("statement or expression expected");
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
  public Env globalEnv = new Env();

  public Map<Stmt, Scope> symbols = new IdentityHashMap<>();
  public Map<Expr, Resolution> decls = new IdentityHashMap<>();

  public Map<Expr, Type> types = new IdentityHashMap<>();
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

//region L-If

// ---------------------------
// AST
// ---------------------------
record BoolLiteral(boolean value) implements Expr {}
record LessThanExpr(Expr left, Expr right) implements Expr {}
record GreaterThanExpr(Expr left, Expr right) implements Expr {}
record EqualsExpr(Expr left, Expr right) implements Expr {}
record NotEqualsExpr(Expr left, Expr right) implements Expr {}

record IfStmt(Expr condition, BlockStmt thenBranch, BlockStmt elseBranch) implements Stmt {}
record TimesStmt(Expr count, String index, BlockStmt body) implements Stmt {}


// ---------------------------
// AST-Builder
// ---------------------------
class LispyLifAstBuilder extends LispyLvarAstBuilder {

    @Override
    public List<Stmt> visitLif(LispyParser.LifContext ctx) {
        return ctx.sform().stream().map(this::visit).map(Stmt.class::cast).toList();
    }

    // ---------------------------
    // Expressions
    // ---------------------------

    // Atom

    @Override
    public Expr visitBoolLit(LispyParser.BoolLitContext ctx) {
        boolean value = Boolean.parseBoolean(ctx.BOOL().getText());
        return new BoolLiteral(value);
    }

    // EForm

    @Override
    public Expr visitLessThanExpr(LispyParser.LessThanExprContext ctx) {
        Expr left = asExpr(visit(ctx.eform(0)));
        Expr right = asExpr(visit(ctx.eform(1)));
        return new LessThanExpr(left, right);
    }

    @Override
    public Expr visitGreaterThanExpr(LispyParser.GreaterThanExprContext ctx) {
        Expr left = asExpr(visit(ctx.eform(0)));
        Expr right = asExpr(visit(ctx.eform(1)));
        return new GreaterThanExpr(left, right);
    }

    @Override
    public Expr visitEqualsExpr(LispyParser.EqualsExprContext ctx) {
        Expr left = asExpr(visit(ctx.eform(0)));
        Expr right = asExpr(visit(ctx.eform(1)));
        return new EqualsExpr(left, right);
    }

    @Override
    public Expr visitNotEqualsExpr(LispyParser.NotEqualsExprContext ctx) {
        Expr left = asExpr(visit(ctx.eform(0)));
        Expr right = asExpr(visit(ctx.eform(1)));
        return new NotEqualsExpr(left, right);
    }

    // ---------------------------
    // Statements
    // ---------------------------

    // (if cond then... [ (else else...) ])
    @Override
    public Stmt visitIfStmt(LispyParser.IfStmtContext ctx) {
        Expr cond = asExpr(visit(ctx.eform()));

        var thenStmts = ctx.thenBranch().sform().stream().map(this::visit).map(this::asStmt).toList();
        var thenBlock = new BlockStmt(thenStmts);

        var elseBlock = new BlockStmt(List.of());
        if (ctx.elseBranch() != null) {
            var elseStmts = ctx.elseBranch().sform().stream().map(this::visit).map(this::asStmt).toList();
            elseBlock = new BlockStmt(elseStmts);
        }

        return new IfStmt(cond, thenBlock, elseBlock);
    }

    // (times 7 (i) body...)
    @Override
    public Stmt visitTimesStmt(LispyParser.TimesStmtContext ctx) {
        Expr count = asExpr(visit(ctx.eform()));
        String index = ctx.ID().getText();
        List<Stmt> stmts = ctx.sform().stream().map(this::visit).map(this::asStmt).toList();
        BlockStmt body = new BlockStmt(stmts);
        return new TimesStmt(count, index, body);
    }

    // ---------------------------
    // Helpers
    // ---------------------------

    @Override
    protected Type typeFrom(String s) {
        return switch (s) {
            case "bool" -> BuiltinType.BOOL;
            default -> super.typeFrom(s);
        };
    }
}


// ---------------------------
// Semantische Analyse
// ---------------------------
class NameResolverLif extends NameResolverLvar {

    @Override
    protected void resolve(Stmt stmt) {
        sema.symbols.put(stmt, scope);

        switch (stmt) {
            case IfStmt(var cond, var thenbranch, var elsebranch) -> {
                resolve(cond);
                resolve(thenbranch);
                resolve(elsebranch);
            }

            case TimesStmt(var count, var index, var body) -> {
                resolve(count);

                beginScope();
                VarDecl indexNode = new VarDecl(index, BuiltinType.INT);
                scope.bind(index, indexNode);
                resolve(body);
                endScope();
            }

            default -> super.resolve(stmt);
        }
    }

    @Override
    protected void resolve(Expr expr) {
        switch (expr) {
            case BoolLiteral _ -> {} // nothing to do
            case LessThanExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);
            case GreaterThanExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);
            case EqualsExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);
            case NotEqualsExpr(var l, var r) -> List.of(l, r).forEach(this::resolve);

            default -> super.resolve(expr);
        }
    }
}

class TypeCheckerLif {
    protected SemaInfo sema;
    protected Scope scope;

    /** entry point */
    public SemaInfo check(List<Stmt> stmts, SemaInfo semaInfo) {
        sema = semaInfo;

        stmts.forEach(this::check);

        return sema;
    }

    // === Traversal ===v

    protected void check(Stmt stmt) {
        scope = sema.symbols.get(stmt);

        switch (stmt) {
            // === L_Var ===
            case ExprStmt(var e) -> check(e);

            case VarDecl(var name, var type, var init) -> {
                Type declared = check(type);
                init.ifPresent(e -> {
                    Type initType = check(e);
                    checkTypes(declared, initType);
                });
            }

            case BlockStmt(var s) -> s.forEach(this::check);

            // === L_If ===
            case IfStmt(var cond, var thenbranch, var elsebranch) -> {
                check(cond); // truthy like in c
                check(thenbranch);
                check(elsebranch);
            }

            case TimesStmt(var count, var index, var body) -> {
                checkNumeric(count);
                check(body);
            }

            default -> throw new RuntimeException("unexpected statement");
        }
    }

    protected Type check(Expr expr) {
        Type type =
            switch (expr) {
                // === L_Int ===
                case IntLiteral _ -> BuiltinType.INT;
                case AddExpr(var l, var r) -> checkNumeric(l, r);
                case SubExpr(var l, var r) -> checkNumeric(l, r);

                // === L_Expr ===
                case MulExpr(var l, var r) -> checkNumeric(l, r);
                case DivExpr(var l, var r) -> checkNumeric(l, r);

                // === L_Var ===
                case VarExpr e -> {
                    Stmt d = sema.decls.get(e).decl();
                    if (d instanceof VarDecl v) yield v.type();
                    throw new RuntimeException("variable expected");
                }

                // === L_If ===
                case BoolLiteral _ -> BuiltinType.BOOL;
                case LessThanExpr(var l, var r) -> checkComparison(l, r);
                case GreaterThanExpr(var l, var r) -> checkComparison(l, r);
                case EqualsExpr(var l, var r) -> checkEquality(l, r);
                case NotEqualsExpr(var l, var r) -> checkEquality(l, r);

                default -> throw new RuntimeException("unexpected expression");
            };

        sema.types.put(expr, type);
        return type;
    }

    protected Type check(Type type) {
        return type; // nothing to do here
    }

    // === Helper ===

    protected Type checkNumeric(Expr e) {
        Type type = check(e);
        if(type != BuiltinType.INT) throw new RuntimeException("numeric type expected");

        return BuiltinType.INT;
    }

    protected Type checkNumeric(Expr lhs, Expr rhs) {
        checkNumeric(lhs);
        checkNumeric(rhs);
        return BuiltinType.INT;
    }

    protected Type checkComparison(Expr lhs, Expr rhs) {
        checkNumeric(lhs, rhs);
        return BuiltinType.BOOL;
    }

    protected Type checkEquality(Expr lhs, Expr rhs) {
        Type lhsType = check(lhs);
        Type rhsType = check(rhs);
        checkTypes(lhsType, rhsType);

        return BuiltinType.BOOL;
    }

    protected void checkTypes(Type expected, Type actual) {
        if(!Objects.equals(expected, actual)) throw new RuntimeException("type mismatch");
    }
}


// ---------------------------
// Runtime
// ---------------------------
record BoolVal(boolean v) implements Value {}

class InterpreterLif extends InterpreterLvar {

    @Override
    public void exec(Stmt stmt) {
        switch (stmt) {
            case IfStmt(var cond, var thenbranch, var elsebranch) ->
                exec(isTruthy(eval(cond)) ? thenbranch : elsebranch);

            case TimesStmt(var count, var index, var body) -> {
                int steps = asInt(eval(count));

                for (int i = 0; i < steps; i++) {
                    env = new Env(env);
                    env.define(index, new IntVal(i));
                    exec(body);
                    env = env.parent();
                }
            }

            default -> super.exec(stmt);
        }
    }

    @Override
    public Value eval(Expr expr) {
        return switch (expr) {
            case BoolLiteral(var v) -> new BoolVal(v);
            case LessThanExpr(var l, var r) -> evalIntIntToBool(l, r, (a, b) -> a < b);
            case GreaterThanExpr(var l, var r) -> evalIntIntToBool(l, r, (a, b) -> a > b);
            case EqualsExpr(var l, var r) -> evalValValToBool(l, r, this::equalsValue);
            case NotEqualsExpr(var l, var r) -> evalValValToBool(l, r, (a, b) -> !equalsValue(a, b));

            default -> super.eval(expr);
        };
    }

    // === Helper ===

    /** default values */
    @Override
    public Value defaultFor(Type t) {
        if (t == BuiltinType.BOOL) return new BoolVal(false);
        return super.defaultFor(t);
    }

    protected Value evalIntIntToBool(Expr l, Expr r, BiPredicate<Integer, Integer> op) {
        int a = asInt(eval(l));
        int b = asInt(eval(r));
        return new BoolVal(op.test(a, b));
    }

    protected Value evalValValToBool(Expr l, Expr r, BiPredicate<Value, Value> op) {
        Value a = eval(l);
        Value b = eval(r);
        return new BoolVal(op.test(a, b));
    }

    protected boolean isTruthy(Value v) {
        return switch (v) {
            case IntVal val -> val.v() != 0;
            case BoolVal val -> val.v();
            default -> true;
        };
    }

    protected boolean equalsValue(Value a, Value b) {
        return switch (a) {
            case IntVal av -> b instanceof IntVal(int v) && av.v() == v;
            case BoolVal av -> b instanceof BoolVal(boolean v) && av.v() == v;
            default -> a == b; // class types
        };
    }
}
//endregion

//region Starter

public class Demo {
  static void main() {
    String source = """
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
    """;

    List<Stmt> ast = antlrParsing(source);

    SemaInfo sema = new SemaInfo();
    new NameResolverLif().resolve(ast, sema);
    new TypeCheckerLif().check(ast, sema);

    var interpreter = new InterpreterLif();
    Value val = interpreter.interpret(ast, sema);

    IO.println(val);
  }

  static List<Stmt> antlrParsing(String source) {
    var input = CharStreams.fromString(source);
    var lexer = new LispyLexer(input);
    var tokens = new CommonTokenStream(lexer);

    var parser = new LispyParser(tokens);
    var parsetree = parser.lif();

    var builder = new LispyLifAstBuilder();
    var ast = builder.visitLif(parsetree);

    return ast;
  }
}
//endregion
