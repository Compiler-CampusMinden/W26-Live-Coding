grammar Lispy;

lvar        : sform* EOF ;
lexpr       : eform EOF ;

eform       : '(' '*' eform eform+ ')'   #mulExpr
            | '(' '/' eform eform+ ')'   #divExpr
            | '(' '+' eform eform+ ')'   #addExpr
            | '(' '-' eform eform+ ')'   #subExpr
            | '(' '-' eform ')'          #unMinusExpr
            | ID                         #varExpr
            | INT                        #numberExpr
            ;

sform
            : exprStmt
            | varDecl
            | letStmt
            ;

exprStmt    : eform ;

// (def x : int 0)
varDecl     : '(' 'def' binding ')' ;

// (let ((a : int 1) (b : int 2)) body...)
// (let body...)
letStmt     : '(' 'let' '(' letBinding* ')' sform+ ')' ;
letBinding  : '(' binding ')' ;

// x : int
// x : int 42
binding     :  ID ':' type eform? ;

type        : 'int'
            ;


INT         : [0-9]+ ;
ID          : [a-zA-Z_][a-zA-Z0-9_]* ;

COMMENT     : ';;' ~[\r\n]* -> skip ;
WS          : [ \t\n\r] -> skip ;
