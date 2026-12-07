grammar Lispy;

lif         : sform* EOF ;
lvar        : sform* EOF ;
lexpr       : eform EOF ;

eform       : '(' '*' eform eform+ ')'   #mulExpr
            | '(' '/' eform eform+ ')'   #divExpr
            | '(' '+' eform eform+ ')'   #addExpr
            | '(' '-' eform eform+ ')'   #subExpr
            | '(' '-' eform ')'          #unMinusExpr
            | '(' '<' eform eform ')'    #lessThanExpr
            | '(' '>' eform eform ')'    #greaterThanExpr
            | '(' '==' eform eform ')'   #equalsExpr
            | '(' '!=' eform eform ')'   #notEqualsExpr
            | ID                         #varExpr
            | INT                        #numberExpr
            | BOOL                       #boolLit
            ;

sform       : exprStmt
            | varDecl
            | letStmt
            | ifStmt
            | timesStmt
            ;

exprStmt    : eform ;

// (def x : int 0)
varDecl     : '(' 'def' binding ')' ;

// (let ((a : int 1) (b : int 2)) body...)
// (let body...)
letStmt     : '(' 'let' '(' letBinding* ')' sform+ ')' ;
letBinding  : '(' binding ')' ;

// (if cond then...)
// (if cond then... (else else...))
ifStmt      : '(' 'if' eform thenBranch elseBranch? ')' ;
thenBranch  : sform+ ;
elseBranch  : '(' 'else' sform+ ')' ;

// (times 7 (i) ...)
timesStmt   : '(' 'times' eform '(' ID ')'  sform+ ')' ;

// x : int
// x : int 42
binding     :  ID ':' type eform? ;

type        : 'int'
            | 'bool'
            ;


INT         : [0-9]+ ;
BOOL        : 'true' | 'false' ;
ID          : [a-zA-Z_][a-zA-Z0-9_]* ;

COMMENT     : ';;' ~[\r\n]* -> skip ;
WS          : [ \t\n\r] -> skip ;
