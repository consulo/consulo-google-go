/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package consulo.go.it;

import com.goide.GoLanguage;
import consulo.application.ReadAction;
import consulo.application.WriteAction;
import consulo.application.internal.TransferredWriteActionService;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.codeStyle.CodeStyleManager;
import consulo.language.codeStyle.CodeStyleSettings;
import consulo.language.codeStyle.CodeStyleSettingsManager;
import consulo.language.codeStyle.internal.state.CodeStyleSchemeState;
import consulo.language.codeStyle.internal.state.CodeStyleXml;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.CodeStyleProperty;
import consulo.language.codeStyle.property.CodeStyleValues;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiFile;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import consulo.util.jdom.JDOMUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.StringReader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The code style of Go, from the saved state to the formatted text.
 *
 * @author VISTALL
 * @since 2026-12-28
 */
@ExtendWith(HeadlessProjectExtension.class)
public class GoCodeStyleTest {
    /**
     * As the versions before the properties have written it.
     */
    private static final String OLD_XML = """
        <value version="173">
          <codeStyleSettings language="go">
            <indentOptions>
              <option name="INDENT_SIZE" value="4" />
              <option name="TAB_SIZE" value="4" />
            </indentOptions>
          </codeStyleSettings>
        </value>
        """;

    private static final String TEXT = """
        package main

        func main() {
        \ts := "hello" +
        \t\t"world"
        }
        """;

    private static int ourFileCount;

    @Test
    public void oldSettingsAreRead() throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        settings.loadState(CodeStyleXml.readScheme(JDOMUtil.load(new StringReader(OLD_XML))));
        CodeStyleValues values = settings.getValues(GoLanguage.INSTANCE);
        assertThat(values.get(StandardCodeStyle.INDENT_SIZE)).isEqualTo(4);
        assertThat(values.get(StandardCodeStyle.TAB_SIZE)).isEqualTo(4);
        assertThat(values.get(StandardCodeStyle.CONTINUATION_INDENT_SIZE)).as("a default of the language").isEqualTo(8);
        assertThat(values.get(StandardCodeStyle.USE_TAB_CHARACTER)).as("a default of the language").isTrue();

        CodeStyleSchemeState state = settings.getState();
        assertThat(state.xml).as("nothing is left as xml").isNull();
        CodeStyleSettings again = new CodeStyleSettings();
        again.loadState(state);
        assertThat(again).isEqualTo(settings);
    }

    @Test
    public void nothingIsWrittenForDefaults() {
        assertThat(new CodeStyleSettings().getState().getLanguage("go")).isNull();
    }

    @Test
    public void indentsAreUsed(CodeInsightTestFixture fixture) throws Exception {
        CodeStyleSettings settings = new CodeStyleSettings();
        assertThat(format(fixture, TEXT, settings)).as("with the defaults").isEqualTo(TEXT);

        CodeStyleValues values = settings.getValues(GoLanguage.INSTANCE);
        values.set(StandardCodeStyle.USE_TAB_CHARACTER, false);
        values.set(StandardCodeStyle.INDENT_SIZE, 2);
        values.set(StandardCodeStyle.CONTINUATION_INDENT_SIZE, 6);
        assertThat(format(fixture, TEXT, settings)).isEqualTo("""
            package main

            func main() {
              s := "hello" +
                    "world"
            }
            """);

        for (CodeStyleProperty<?> property : values.getDescription().getGroups().getFirst().getProperties()) {
            if (values.isSet(property)) {
                assertThat(isOnPage(property)).as(property.getName()).isTrue();
            }
        }
    }

    private static boolean isOnPage(CodeStyleProperty<?> property) {
        return CodeStyleDescription.forLanguage(GoLanguage.INSTANCE).getPages().stream()
            .flatMap(page -> page.getSections().stream())
            .flatMap(section -> section.getRows().stream())
            .anyMatch(row -> row.property() == property);
    }

    private static String format(CodeInsightTestFixture fixture, String text, CodeStyleSettings settings) throws Exception {
        Project project = fixture.getProject();
        PsiFile file = fixture.addFileToProject("src/f" + ourFileCount++ + "/main.go", text);
        CodeStyleSettingsManager manager = CodeStyleSettingsManager.getInstance(project);
        manager.setTemporarySettings(settings);
        try {
            WriteAction.run(() -> project.getApplication()
                .getInstance(TransferredWriteActionService.class)
                .runOnEdtWithTransferredWriteActionAndWait(() -> CommandProcessor.getInstance().newCommand().project(project)
                    .run(() -> CodeStyleManager.getInstance(project).reformatText(file, 0, file.getTextLength()))));
        }
        finally {
            manager.dropTemporarySettings();
        }
        return ReadAction.compute(() -> PsiDocumentManager.getInstance(project).getDocument(file).getText());
    }
}
