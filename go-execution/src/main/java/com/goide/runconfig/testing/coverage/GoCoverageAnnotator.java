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

package com.goide.runconfig.testing.coverage;

import consulo.execution.coverage.data.CoverageProjectData;
import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.ServiceAPI;
import consulo.annotation.component.ServiceImpl;
import consulo.application.progress.ProgressIndicatorProvider;
import consulo.execution.coverage.BaseCoverageAnnotator;
import consulo.execution.coverage.CoverageDataManager;
import consulo.execution.coverage.CoverageSuite;
import consulo.execution.coverage.CoverageSuitesBundle;
import consulo.language.content.FileIndexFacade;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.PsiFile;
import consulo.module.content.ProjectRootManager;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.util.VirtualFileUtil;
import consulo.virtualFileSystem.util.VirtualFileVisitor;
import jakarta.inject.Inject;
import org.jetbrains.annotations.TestOnly;

import org.jspecify.annotations.Nullable;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ServiceAPI(ComponentScope.PROJECT)
@ServiceImpl
public class GoCoverageAnnotator extends BaseCoverageAnnotator {
  private static final String STATEMENTS_SUFFIX = "% statements";
  private static final String FILES_SUFFIX = "% files";

  private final Map<String, FileCoverageInfo> myFileCoverageInfos = new ConcurrentHashMap<>();
  private final Map<String, DirCoverageInfo> myDirCoverageInfos = new ConcurrentHashMap<>();

  @Inject
  public GoCoverageAnnotator(Project project) {
    super(project);
  }

  public static GoCoverageAnnotator getInstance(Project project) {
    return project.getInstance(GoCoverageAnnotator.class);
  }

  @Nullable
  @Override
  public String getDirCoverageInformationString(PsiDirectory directory,
                                                CoverageSuitesBundle bundle,
                                                CoverageDataManager manager) {
    DirCoverageInfo dirCoverageInfo = myDirCoverageInfos.get(directory.getVirtualFile().getPath());
    if (dirCoverageInfo == null) {
      return null;
    }

    if (manager.isSubCoverageActive()) {
      return dirCoverageInfo.coveredLineCount > 0 ? "covered" : null;
    }

    return getDirCoverageString(dirCoverageInfo);
  }

  @Nullable
  private static String getDirCoverageString(DirCoverageInfo dirCoverageInfo) {
    String filesCoverageInfo = getFilesCoverageString(dirCoverageInfo);
    if (filesCoverageInfo != null) {
      StringBuilder builder = new StringBuilder();
      builder.append(filesCoverageInfo);
      String statementsCoverageInfo = getStatementsCoverageString(dirCoverageInfo);
      if (statementsCoverageInfo != null) {
        builder.append(", ").append(statementsCoverageInfo);
      }
      return builder.toString();
    }
    return null;
  }

  @Nullable
  @TestOnly
  public String getDirCoverageInformationString(VirtualFile file) {
    DirCoverageInfo coverageInfo = myDirCoverageInfos.get(file.getPath());
    return coverageInfo != null ? getDirCoverageString(coverageInfo) : null;
  }

  @Nullable
  @Override
  public String getFileCoverageInformationString(PsiFile file,
                                                 CoverageSuitesBundle bundle,
                                                 CoverageDataManager manager) {
    FileCoverageInfo coverageInfo = myFileCoverageInfos.get(file.getVirtualFile().getPath());
    if (coverageInfo == null) {
      return null;
    }

    if (manager.isSubCoverageActive()) {
      return coverageInfo.coveredLineCount > 0 ? "covered" : null;
    }

    return getStatementsCoverageString(coverageInfo);
  }

  @Nullable
  @TestOnly
  public String getFileCoverageInformationString(VirtualFile file) {
    FileCoverageInfo coverageInfo = myFileCoverageInfos.get(file.getPath());
    return coverageInfo != null ? getStatementsCoverageString(coverageInfo) : null;
  }

  @Nullable
  @Override
  public DirCoverageInfo getDirCoverageInfo(PsiDirectory directory, CoverageSuitesBundle currentSuite) {
    DirCoverageInfo info = myDirCoverageInfos.get(directory.getVirtualFile().getPath());
    return info == null || info.totalFilesCount == 0 ? null : info;
  }

  @Nullable
  @Override
  public FileCoverageInfo getFileCoverageInfo(PsiFile file, CoverageSuitesBundle currentSuite) {
    return myFileCoverageInfos.get(file.getVirtualFile().getPath());
  }

  @Override
  public void onSuiteChosen(CoverageSuitesBundle newSuite) {
    super.onSuiteChosen(newSuite);
    myFileCoverageInfos.clear();
    myDirCoverageInfos.clear();
  }

  @Nullable
  @Override
  protected Runnable createRenewRequest(CoverageSuitesBundle bundle, CoverageDataManager manager) {
    GoCoverageProjectData data = new GoCoverageProjectData();
    for (CoverageSuite suite : bundle.getSuites()) {
      CoverageProjectData toMerge = suite.getCoverageData(manager);
      if (toMerge != null) {
        data.merge(toMerge);
      }
    }

    return () -> {
      annotateAllFiles(data, manager.doInReadActionIfProjectOpen(() -> ProjectRootManager.getInstance(getProject()).getContentRoots()));
      manager.triggerPresentationUpdate();
    };
  }

  private DirCoverageInfo getOrCreateDirectoryInfo(VirtualFile file) {
    return myDirCoverageInfos.computeIfAbsent(file.getPath(), s -> new DirCoverageInfo());
  }

  private FileCoverageInfo getOrCreateFileInfo(VirtualFile file) {
    return myFileCoverageInfos.computeIfAbsent(file.getPath(), s -> new FileCoverageInfo());
  }

  @Nullable
  private static String getStatementsCoverageString(FileCoverageInfo info) {
    double percent = calcPercent(info.coveredLineCount, info.totalLineCount);
    return info.totalLineCount > 0 ? new DecimalFormat("##.#" + STATEMENTS_SUFFIX, DecimalFormatSymbols.getInstance(Locale.US))
      .format(percent) : null;
  }

  @Nullable
  private static String getFilesCoverageString(DirCoverageInfo info) {
    double percent = calcPercent(info.coveredFilesCount, info.totalFilesCount);
    return info.totalFilesCount > 0
           ? new DecimalFormat("##.#" + FILES_SUFFIX, DecimalFormatSymbols.getInstance(Locale.US)).format(percent)
           : null;
  }

  private static double calcPercent(int covered, int total) {
    return total != 0 ? (double)covered / total : 0;
  }

  public void annotateAllFiles(GoCoverageProjectData data,
                               @Nullable VirtualFile... contentRoots) {
    if (contentRoots != null) {
      for (VirtualFile root : contentRoots) {
        VirtualFileUtil.visitChildrenRecursively(root, new VirtualFileVisitor() {
          @Override
          public Result visitFileEx(VirtualFile file) {
            ProgressIndicatorProvider.checkCanceled();

            if (file.isDirectory() && !FileIndexFacade.getInstance(getProject()).isInContent(file)) {
              return SKIP_CHILDREN;
            }
            if (!file.isDirectory() && GoCoverageEngine.INSTANCE.coverageProjectViewStatisticsApplicableTo(file)) {
              DirCoverageInfo dirCoverageInfo = getOrCreateDirectoryInfo(file.getParent());
              FileCoverageInfo fileCoverageInfo = getOrCreateFileInfo(file);
              data.processFile(file.getPath(), rangeData -> {
                if (rangeData.hits() > 0) {
                  fileCoverageInfo.coveredLineCount += rangeData.statements();
                }
                fileCoverageInfo.totalLineCount += rangeData.statements();
                return true;
              });

              if (fileCoverageInfo.totalLineCount > 0) {
                dirCoverageInfo.totalLineCount += fileCoverageInfo.totalLineCount;
                dirCoverageInfo.totalFilesCount++;
              }
              if (fileCoverageInfo.coveredLineCount > 0) {
                dirCoverageInfo.coveredLineCount += fileCoverageInfo.coveredLineCount;
                dirCoverageInfo.coveredFilesCount++;
              }
            }
            return CONTINUE;
          }

          @Override
          public void afterChildrenVisited(VirtualFile file) {
            if (file.isDirectory()) {
              DirCoverageInfo currentCoverageInfo = getOrCreateDirectoryInfo(file);
              DirCoverageInfo parentCoverageInfo = getOrCreateDirectoryInfo(file.getParent());
              parentCoverageInfo.totalFilesCount += currentCoverageInfo.totalFilesCount;
              parentCoverageInfo.coveredFilesCount += currentCoverageInfo.coveredFilesCount;
              parentCoverageInfo.totalLineCount += currentCoverageInfo.totalLineCount;
              parentCoverageInfo.coveredLineCount += currentCoverageInfo.coveredLineCount;
            }
          }
        });
      }
    }
  }
}
