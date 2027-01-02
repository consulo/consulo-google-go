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

import consulo.annotation.access.RequiredReadAction;
import consulo.language.editor.intention.IntentionContext;
import consulo.language.editor.intention.SingleFixIntentionTool;
import consulo.language.psi.PsiElement;
import consulo.localize.LocalizeValue;
import org.jspecify.annotations.Nullable;

/**
 * An intention for the leaf after the caret, and if it gives nothing for the one before.
 */
abstract class GoCaretIntentionTool extends SingleFixIntentionTool {
  @Override
  @RequiredReadAction
  protected final @Nullable LocalizeValue getFixName(IntentionContext context) {
    return findElement(context) == null ? null : getName();
  }

  @Override
  @RequiredReadAction
  protected final void applyFix(IntentionContext context) {
    PsiElement element = findElement(context);
    if (element != null) {
      applyFix(context, element);
    }
  }

  @RequiredReadAction
  private @Nullable PsiElement findElement(IntentionContext context) {
    if (!IntentionContext.canModify(context.file())) {
      return null;
    }
    PsiElement right = context.findLeaf();
    if (right == null || isAvailable(right)) {
      return right;
    }
    PsiElement left = context.file().findElementAt(context.offset() - 1);
    return left != null && isAvailable(left) ? left : null;
  }

  @RequiredReadAction
  protected abstract boolean isAvailable(PsiElement element);

  protected abstract void applyFix(IntentionContext context, PsiElement element);
}
