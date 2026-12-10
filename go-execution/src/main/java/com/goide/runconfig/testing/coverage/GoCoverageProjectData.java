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
import consulo.execution.coverage.data.CoverageUnit;
import consulo.execution.coverage.data.CoverageUnitImpl;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public class GoCoverageProjectData implements CoverageProjectData {
    private final Map<String, FileData> myFilesData = new HashMap<>();
    private final Map<String, CoverageUnit> myUnits = new HashMap<>();

    public void processFiles(Predicate<FileData> processor) {
        for (FileData fileData : myFilesData.values()) {
            if (!processor.test(fileData)) {
                return;
            }
        }
    }

    public void processFile(String filePath, Predicate<RangeData> processor) {
        FileData fileData = myFilesData.get(filePath);
        if (fileData != null) {
            for (RangeData rangeData : fileData.myRangesData.values()) {
                if (!processor.test(rangeData)) {
                    return;
                }
            }
        }
    }

    public void addData(String filePath, int startLine, int startColumn, int endLine, int endColumn, int statements, int hits) {
        FileData fileData = myFilesData.computeIfAbsent(filePath, FileData::new);
        fileData.add(startLine, startColumn, endLine, endColumn, statements, hits);
    }

    @Nullable
    @Override
    public CoverageUnit getUnit(String name) {
        return myUnits.get(name);
    }

    @Override
    public CoverageUnit getOrCreateUnit(String name) {
        return myUnits.computeIfAbsent(name, CoverageUnitImpl::new);
    }

    @Override
    public Collection<CoverageUnit> getUnits() {
        return myUnits.values();
    }

    @Override
    public void merge(CoverageProjectData data) {
        if (data instanceof GoCoverageProjectData goData) {
            for (Map.Entry<String, FileData> entry : goData.myFilesData.entrySet()) {
                String filePath = entry.getKey();
                FileData fileData = myFilesData.get(filePath);
                FileData fileDataToMerge = entry.getValue();
                if (fileData != null) {
                    for (Map.Entry<String, RangeData> dataEntry : fileDataToMerge.myRangesData.entrySet()) {
                        fileData.myRangesData.merge(
                            dataEntry.getKey(),
                            dataEntry.getValue(),
                            (a, b) -> new RangeData(
                                a.startLine(),
                                a.startColumn(),
                                a.endLine(),
                                a.endColumn(),
                                a.statements(),
                                a.hits() + b.hits()
                            )
                        );
                    }
                }
                else {
                    myFilesData.put(filePath, fileDataToMerge);
                }
            }
        }
    }

    @Override
    public boolean equals(@Nullable Object o) {
        return this == o
            || o instanceof GoCoverageProjectData that && myFilesData.equals(that.myFilesData);
    }

    @Override
    public int hashCode() {
        return myFilesData.hashCode();
    }

    public static class FileData {
        public final String myFilePath;
        public final Map<String, RangeData> myRangesData = new HashMap<>();

        public FileData(String filePath) {
            myFilePath = filePath;
        }

        public void add(int startLine, int startColumn, int endLine, int endColumn, int statements, int hits) {
            myRangesData.put(
                rangeKey(startLine, startColumn, endLine, endColumn),
                new RangeData(startLine, startColumn, endLine, endColumn, statements, hits)
            );
        }

        @Override
        public boolean equals(@Nullable Object o) {
            return this == o
                || o instanceof FileData that && myFilePath.equals(that.myFilePath) && myRangesData.equals(that.myRangesData);
        }

        @Override
        public int hashCode() {
            return 31 * myFilePath.hashCode() + myRangesData.hashCode();
        }
    }

    public record RangeData(
        int startLine,
        int startColumn,
        int endLine,
        int endColumn,
        int statements,
        int hits
    ) {
        @Override
        public String toString() {
            return rangeKey(startLine, startColumn, endLine, endColumn) + "; hits: " + hits + "; statements: " + statements;
        }
    }

    private static String rangeKey(int startLine, int startColumn, int endLine, int endColumn) {
        return startLine + ":" + startColumn + "-" + endLine + ":" + endColumn;
    }
}
