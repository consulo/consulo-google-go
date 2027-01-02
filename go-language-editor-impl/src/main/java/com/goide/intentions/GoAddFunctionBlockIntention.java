/*
 * Copyright 2013-2016 Sergey Ignatov, Alexander Zolotov, Florin Patan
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

package com.goide.intentions;

import com.goide.GoFileType;
import com.goide.GoLanguage;
import com.goide.editor.smart.GoSmartEnterProcessor;
import com.goide.psi.GoBlock;
import com.goide.psi.GoFunctionOrMethodDeclaration;
import com.goide.psi.impl.GoElementFactory;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.codeEditor.Editor;
import consulo.go.localize.GoLocalize;
import consulo.language.Language;
import consulo.language.editor.intention.ElementIntentionTool;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.IntentionExample;
import consulo.language.editor.intention.preview.IntentionPreviewInfo;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.util.lang.ObjectUtil;
import org.jspecify.annotations.Nullable;

import java.util.List;

@ExtensionImpl
public class GoAddFunctionBlockIntention extends ElementIntentionTool {
  public static final LocalizeValue NAME = LocalizeValue.localizeTODO("Add function body");

  @Override
  public String getId() {
    return "go.add.function.body";
  }

  @Override
  public Language getLanguage() {
    return GoLanguage.INSTANCE;
  }

  @Override
  public LocalizeValue[] getGroupPath() {
    return new LocalizeValue[0];
  }

  @Override
  public LocalizeValue getDescription() {
    return GoLocalize.intentionGoAddFunctionBlockDescription();
  }

  @Override
  public List<IntentionExample> getExamples() {
    return List.of(new IntentionExample(
      GoFileType.INSTANCE,
      GoLocalize.intentionGoAddFunctionBlockBefore(),
      GoLocalize.intentionGoAddFunctionBlockAfter()
    ));
  }

  @Override
  public LocalizeValue getName() {
    return NAME;
  }

  @Override
  @RequiredReadAction
  protected @Nullable LocalizeValue getFixName(IntentionContext context, PsiElement element) {
    PsiElement parent = element.getParent();
    return parent instanceof GoFunctionOrMethodDeclaration && ((GoFunctionOrMethodDeclaration)parent).getBlock() == null ? getName() : null;
  }

  @Override
  protected void applyFix(IntentionContext context, PsiElement element) {
    Project project = context.project();
    Editor editor = context.editor();
    PsiElement parent = element.getParent();
    if (parent instanceof GoFunctionOrMethodDeclaration) {
      GoBlock block = ((GoFunctionOrMethodDeclaration)parent).getBlock();
      if (block == null) {
        GoBlock newBlock = ObjectUtil.tryCast(parent.add(GoElementFactory.createBlock(project)), GoBlock.class);
        if (newBlock != null) {
          PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(editor.getDocument());
          new GoSmartEnterProcessor.PlainEnterProcessor().doEnter(newBlock, newBlock.getContainingFile(), editor, false);
        }
      }
    }
  }

  @Override
  protected IntentionPreviewInfo generatePreview(IntentionContext previewContext) {
    return IntentionPreviewInfo.EMPTY;
  }
}
