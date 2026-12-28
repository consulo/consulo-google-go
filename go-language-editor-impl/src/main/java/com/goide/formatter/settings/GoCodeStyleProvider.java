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
package com.goide.formatter.settings;

import com.goide.GoFileType;
import com.goide.GoLanguage;
import consulo.annotation.component.ExtensionImpl;
import consulo.go.localize.GoLocalize;
import consulo.language.Language;
import consulo.language.codeStyle.property.CodeStyleDescription;
import consulo.language.codeStyle.property.LanguageCodeStyleProvider;
import consulo.language.codeStyle.property.StandardCodeStyle;
import consulo.language.codeStyle.property.StandardCodeStylePages;
import consulo.language.codeStyle.property.StandardIndents;

/**
 * @author VISTALL
 * @since 2026-12-28
 */
@ExtensionImpl
public class GoCodeStyleProvider implements LanguageCodeStyleProvider {
    @Override
    public Language getLanguage() {
        return GoLanguage.INSTANCE;
    }

    @Override
    public void describe(CodeStyleDescription description) {
        description.defaults()
            .set(StandardCodeStyle.USE_TAB_CHARACTER, true)
            .set(StandardCodeStyle.TAB_SIZE, 8)
            .set(StandardCodeStyle.INDENT_SIZE, 8)
            .set(StandardCodeStyle.CONTINUATION_INDENT_SIZE, 8)
            .set(StandardCodeStyle.LINE_COMMENT_AT_FIRST_COLUMN, false)
            .set(StandardCodeStyle.BLOCK_COMMENT_AT_FIRST_COLUMN, false);

        description.indents(StandardIndents.SMART);
        description.page(StandardCodeStylePages.INDENTS).sample(GoLocalize.codestyleSample(), GoFileType.INSTANCE);
    }
}
