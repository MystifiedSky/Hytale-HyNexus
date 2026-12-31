package io.github.mystifiedsky.hynexus;

import com.intellij.codeInsight.completion.*;
import com.intellij.codeInsight.lookup.LookupElementBuilder;
import com.intellij.extapi.psi.*;
import com.intellij.lang.*;
import com.intellij.lexer.*;
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.*;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.IconLoader;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.*;
import com.intellij.psi.tree.*;
import com.intellij.util.ProcessingContext;
import com.intellij.patterns.PlatformPatterns;
import java.util.*;
import javax.swing.Icon;

public final class HytaleUi extends LanguageFileType {
    public static final class UiLanguage extends Language {
        public static final UiLanguage INSTANCE=new UiLanguage();
        private UiLanguage() {super("HyNexusUI");}
    }
    public static final HytaleUi INSTANCE=new HytaleUi();
    private HytaleUi() {super(UiLanguage.INSTANCE);}
    @Override public String getName() {return "HyNexus UI";}
    @Override public String getDescription() {return "Hytale UI source";}
    @Override public String getDefaultExtension() {return "ui";}
    @Override public Icon getIcon() {return IconLoader.getIcon("/icons/hynexus.svg",HytaleUi.class);}

    private static IElementType token(String name) {return new IElementType(name,UiLanguage.INSTANCE);}
    private static final IElementType WORD=token("word"), STRING=token("string"), COMMENT=token("comment"),
            NUMBER=token("number"), REFERENCE=token("reference"), COLOR=token("color"), OTHER=token("punctuation"),
            L=token("{"),R=token("}"),LP=token("("),RP=token(")"),LB=token("["),RB=token("]");
    private static final Map<Character,IElementType> PUNCT=Map.of('{',L,'}',R,'(',LP,')',RP,'[',LB,']',RB);
    private static final Map<IElementType,IElementType> CLOSERS=Map.of(L,R,LP,RP,LB,RB);

    static final class Scanner extends LexerBase {
        private CharSequence text;
        private int offset,end,limit;
        private IElementType type;
        @Override public void start(CharSequence input,int start,int finish,int state) {
            text=input;end=start;limit=finish;advance();
        }
        @Override public int getState() {return 0;}
        @Override public int getTokenStart() {return offset;}
        @Override public int getTokenEnd() {return end;}
        @Override public IElementType getTokenType() {return type;}
        @Override public CharSequence getBufferSequence() {return text;}
        @Override public int getBufferEnd() {return limit;}
        private char ch() {return end<limit?text.charAt(end):0;}
        @Override public void advance() {
            offset=end;
            if (end>=limit) {type=null;return;}
            char c=text.charAt(end++);
            if (Character.isWhitespace(c)) {
                while (Character.isWhitespace(ch())) end++;
                type=TokenType.WHITE_SPACE;
            } else if (c=='/' && ch()=='/') {
                while (end<limit && ch()!='\n') end++;
                type=COMMENT;
            } else if (c=='/' && ch()=='*') {
                end++;
                while (end<limit) if (text.charAt(end++)=='*' && ch()=='/') {end++;break;}
                type=COMMENT;
            } else if (c=='"' || c=='\'') {
                while (end<limit) {
                    char q=text.charAt(end++);
                    if (q==c) break;
                    if (q=='\\' && end<limit) end++;
                }
                type=STRING;
            } else if (Character.isDigit(c) || c=='-' && Character.isDigit(ch())) {
                while (Character.isDigit(ch()) || ch()=='.') end++;
                type=NUMBER;
            } else if (Character.isLetter(c)||"_#@$%".indexOf(c)>=0) {
                while (Character.isLetterOrDigit(ch()) || ch()=='_') end++;
                type="#%@$".indexOf(c)>=0?REFERENCE:WORD;
                if (c=='#' && (end-offset==7 || end-offset==9) &&
                        text.subSequence(offset+1,end).toString().matches("[a-fA-F0-9]+")) type=COLOR;
            } else type=PUNCT.getOrDefault(c,OTHER);
        }
    }

    public static final class Parser implements ParserDefinition {
        private static final IFileElementType FILE=new IFileElementType(UiLanguage.INSTANCE);
        @Override public Lexer createLexer(Project project) {return new Scanner();}
        @Override public PsiParser createParser(Project project) {
            return (root,builder) -> {
                var marker=builder.mark();
                var stack=new ArrayDeque<IElementType>();
                while (!builder.eof()) {
                    var t=builder.getTokenType();
                    if (CLOSERS.containsKey(t)) stack.push(CLOSERS.get(t));
                    else if (CLOSERS.containsValue(t) && (stack.isEmpty() || stack.pop()!=t))
                        builder.error("Mismatched delimiter");
                    builder.advanceLexer();
                }
                if (!stack.isEmpty()) builder.error("Expected "+stack.peek());
                marker.done(root);
                return builder.getTreeBuilt();
            };
        }
        @Override public IFileElementType getFileNodeType() {return FILE;}
        @Override public TokenSet getCommentTokens() {return TokenSet.create(COMMENT);}
        @Override public TokenSet getStringLiteralElements() {return TokenSet.create(STRING);}
        @Override public PsiElement createElement(ASTNode node) {return new ASTWrapperPsiElement(node);}
        @Override public PsiFile createFile(FileViewProvider view) {
            return new PsiFileBase(view,UiLanguage.INSTANCE) {
                @Override public FileType getFileType() {return INSTANCE;}
            };
        }
    }

    public static final class Highlight extends SyntaxHighlighterFactory {
        @Override public SyntaxHighlighter getSyntaxHighlighter(Project project,VirtualFile file) {
            boolean enabled=ServerSettings.uiEnabled(project);
            return new SyntaxHighlighterBase() {
                @Override public Lexer getHighlightingLexer() {return new Scanner();}
                @Override public TextAttributesKey[] getTokenHighlights(IElementType t) {
                    if (!enabled) return TextAttributesKey.EMPTY_ARRAY;
                    if (t==COMMENT) return pack(DefaultLanguageHighlighterColors.LINE_COMMENT);
                    if (t==STRING) return pack(DefaultLanguageHighlighterColors.STRING);
                    if (t==NUMBER || t==COLOR) return pack(DefaultLanguageHighlighterColors.NUMBER);
                    if (t==REFERENCE) return pack(DefaultLanguageHighlighterColors.INSTANCE_FIELD);
                    if (t==WORD) return pack(DefaultLanguageHighlighterColors.KEYWORD);
                    return TextAttributesKey.EMPTY_ARRAY;
                }
            };
        }
    }
    public static final class Braces implements PairedBraceMatcher {
        @Override public BracePair[] getPairs() {
            return new BracePair[]{new BracePair(L,R,true),new BracePair(LP,RP,false),new BracePair(LB,RB,false)};
        }
        @Override public boolean isPairedBracesAllowedBeforeType(IElementType left,IElementType right) {return true;}
        @Override public int getCodeConstructStart(PsiFile file,int offset) {return offset;}
    }
    public static final class Complete extends CompletionContributor {
        public Complete() {
            extend(CompletionType.BASIC,PlatformPatterns.psiElement(WORD),new CompletionProvider<>() {
                @Override protected void addCompletions(CompletionParameters params,ProcessingContext context,CompletionResultSet results) {
                    if (!ServerSettings.uiEnabled(params.getPosition().getProject())) return;
                    for (String item:List.of("Group","Label","Button","TextButton","TextField","CheckBox","Slider",
                            "Anchor","LayoutMode","Background","Padding","Text","Style","Visible","Width","Height",
                            "Left","Right","Top","Bottom","FontSize","TextColor","Alignment"))
                        results.addElement(LookupElementBuilder.create(item).withTypeText("Hytale UI"));
                }
            });
        }
    }
}
