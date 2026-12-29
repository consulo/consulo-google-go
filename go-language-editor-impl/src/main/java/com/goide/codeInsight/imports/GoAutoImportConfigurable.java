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
package com.goide.codeInsight.imports;

import com.goide.project.GoExcludedPathsSettings;
import consulo.annotation.component.ExtensionImpl;
import consulo.application.localize.ApplicationLocalize;
import consulo.configurable.Configurable;
import consulo.configurable.ConfigurationException;
import consulo.configurable.ProjectConfigurable;
import consulo.configurable.SimpleConfigurableByProperties;
import consulo.disposer.Disposable;
import consulo.go.localize.GoLocalize;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.ui.CheckBox;
import consulo.ui.Component;
import consulo.ui.InputBoxBuilder;
import consulo.ui.ListBox;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.ex.action.AnActionEvent;
import consulo.ui.ex.toolbar.AddAction;
import consulo.ui.ex.toolbar.DownMoveAction;
import consulo.ui.ex.toolbar.EditAction;
import consulo.ui.ex.toolbar.RemoveAction;
import consulo.ui.ex.toolbar.ToolbarDecoratorBuilderFactory;
import consulo.ui.ex.toolbar.UpMoveAction;
import consulo.ui.layout.DockLayout;
import consulo.ui.layout.LabeledLayout;
import consulo.ui.layout.LabeledLayoutStyle;
import consulo.ui.layout.VerticalLayout;
import consulo.ui.model.FlatDataModel;
import consulo.ui.model.MutableFlatDataModel;
import consulo.util.collection.ArrayUtil;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@ExtensionImpl
public class GoAutoImportConfigurable extends SimpleConfigurableByProperties implements ProjectConfigurable, Configurable.NoScroll {
    private final Project myProject;
    private final Provider<GoCodeInsightSettings> myCodeInsightSettings;
    private final Provider<GoExcludedPathsSettings> myExcludedSettings;

    private final MutableFlatDataModel<String> myExcludedPaths = FlatDataModel.of(List.of());
    private @Nullable ListBox<String> myExcludedPathsList;

    @Inject
    public GoAutoImportConfigurable(
        Project project,
        Provider<GoCodeInsightSettings> codeInsightSettings,
        Provider<GoExcludedPathsSettings> excludedSettings
    ) {
        myProject = project;
        myCodeInsightSettings = codeInsightSettings;
        myExcludedSettings = excludedSettings;
    }

    @Override
    public String getId() {
        return "go.autoimport";
    }

    @Override
    public @Nullable String getParentId() {
        return "editor.preferences.import";
    }

    @Override
    public LocalizeValue getDisplayName() {
        return GoLocalize.goLanguageDisplayName();
    }

    @Override
    @RequiredUIAccess
    protected Component createLayout(PropertyBuilder propertyBuilder, Disposable uiDisposable) {
        GoCodeInsightSettings settings = myCodeInsightSettings.get();

        VerticalLayout options = VerticalLayout.create();

        CheckBox showImportPopup = CheckBox.create(ApplicationLocalize.checkboxShowImportPopup());
        propertyBuilder.add(showImportPopup, settings::isShowImportPopup, settings::setShowImportPopup);
        options.add(showImportPopup);

        CheckBox unambiguousImports = CheckBox.create(ApplicationLocalize.checkboxAddUnambiguousImportsOnTheFly());
        propertyBuilder.add(
            unambiguousImports,
            settings::isAddUnambiguousImportsOnTheFly,
            settings::setAddUnambiguousImportsOnTheFly
        );
        options.add(unambiguousImports);

        DockLayout layout = DockLayout.create();
        layout.top(options);
        if (!myProject.isDefault()) {
            // the list takes the rest of the page
            layout.center(LabeledLayout.create(
                ApplicationLocalize.excludeFromCompletionGroup(),
                createExcludedPaths(),
                LabeledLayoutStyle.NO_INDENT
            ));
        }
        return layout;
    }

    @RequiredUIAccess
    private Component createExcludedPaths() {
        ListBox<String> list = ListBox.create(myExcludedPaths);
        myExcludedPathsList = list;

        return ToolbarDecoratorBuilderFactory.getInstance()
            .create(list)
            .addOrReplaceAction(new AddAction<String>() {
                @Override
                @RequiredUIAccess
                protected void doAdd(AnActionEvent e) {
                    enterPath(list);
                }
            })
            .addOrReplaceAction(new RemoveAction<String>() {
                @Override
                @RequiredUIAccess
                protected void doRemove(String path, AnActionEvent e) {
                    myExcludedPaths.remove(path);
                }
            })
            .disableAction(EditAction.class)
            .disableAction(UpMoveAction.class)
            .disableAction(DownMoveAction.class)
            .build();
    }

    @RequiredUIAccess
    private void enterPath(ListBox<String> list) {
        InputBoxBuilder.text()
            .title(GoLocalize.goAutoImportExcludeTitle())
            .text(GoLocalize.goAutoImportExcludePrompt())
            .showAsync(list)
            .whenComplete((path, error) -> {
                if (path != null && !path.isBlank()) {
                    addExcludedPath(list, path.trim());
                }
            });
    }

    @RequiredUIAccess
    private void addExcludedPath(ListBox<String> list, String path) {
        int index = 0;
        while (index < myExcludedPaths.getSize() && myExcludedPaths.get(index).compareTo(path) < 0) {
            index++;
        }

        if (index == myExcludedPaths.getSize() || !myExcludedPaths.get(index).equals(path)) {
            myExcludedPaths.add(path, index);
        }
        list.setValue(path);
    }

    @RequiredUIAccess
    public void focusList() {
        ListBox<String> list = myExcludedPathsList;
        if (list == null) {
            return;
        }

        if (myExcludedPaths.getSize() > 0) {
            list.setValue(myExcludedPaths.get(0));
        }
        list.focus();
    }

    private List<String> getExcludedPaths() {
        List<String> paths = new ArrayList<>();
        for (String path : myExcludedPaths) {
            paths.add(path);
        }
        return paths;
    }

    /**
     * The completion appends the paths it excludes, the page shows them sorted.
     */
    private List<String> getSavedPaths() {
        String[] paths = myExcludedSettings.get().getExcludedPackages().clone();
        Arrays.sort(paths);
        return List.of(paths);
    }

    @Override
    @RequiredUIAccess
    protected boolean isModified(LayoutWrapper component) {
        return super.isModified(component) || !getExcludedPaths().equals(getSavedPaths());
    }

    @Override
    @RequiredUIAccess
    protected void reset(LayoutWrapper component) {
        super.reset(component);

        myExcludedPaths.replaceAll(getSavedPaths());
    }

    @Override
    @RequiredUIAccess
    protected void apply(LayoutWrapper component) throws ConfigurationException {
        super.apply(component);

        List<String> paths = getExcludedPaths();
        if (!paths.equals(getSavedPaths())) {
            myExcludedSettings.get().setExcludedPackages(ArrayUtil.toStringArray(paths));
        }
    }

    @Override
    @RequiredUIAccess
    protected void disposeUIResources(LayoutWrapper component) {
        super.disposeUIResources(component);

        myExcludedPathsList = null;
    }
}
