/*
 * Copyright 2025 Patrik Karlström <patrik@trixon.se>.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package se.trixon.pixollage.cli;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.lang.System.Logger;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.IVersionProvider;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.PicocliException;
import se.trixon.almond.core.PomInfo;
import se.trixon.pixollage.cli.PixollageCli.VersionProvider;

/**
 *
 * @author Patrik Karlström <patrik@trixon.se>
 */
@Command(name = "pixollage-cli", versionProvider = VersionProvider.class, mixinStandardHelpOptions = true)
public class PixollageCli implements Runnable {

    private static final System.Logger LOG = System.getLogger(PixollageCli.class.getName());

    @Option(names = {"-c", "--border-color"}, description = "border color", converter = ColorConverter.class)
    Color borderColor = Color.BLACK;
    @Option(names = {"-s", "--border-size"}, description = "border size in percent")
    double borderSize = 1.0;
    @Option(names = {"-h", "--height"}, description = "height of the collage in pixels")
    int height = 1080;
    @Option(names = {"-l", "--layout"}, description = "layout of the collage", converter = LayoutConverter.class)
    Layout layout = Layout.RANDOM;
    @Option(names = {"-o", "--out"}, description = "target file", required = true)
    File out;
    @Option(names = {"--help"}, usageHelp = true, description = "display this help message")
    boolean usageHelpRequested;
    @Option(names = {"--version"}, versionHelp = true, description = "display version info")
    boolean versionInfoRequested;
    @Option(names = {"-w", "--width"}, description = "width of the collage in pixels")
    int width = 1600;
    @Parameters(arity = "1..*", paramLabel = "<FILE>", description = "photos to be included in the collage")
    private ArrayList<File> files;
    private final Engine mEngine = Engine.getInstance();

    public static void main(String[] args) {
        var commandLine = new CommandLine(new PixollageCli());
        try {
            commandLine.parseArgs(args);
            if (commandLine.isUsageHelpRequested()) {
                commandLine.usage(System.out);
                return;
            } else if (commandLine.isVersionHelpRequested()) {
                commandLine.printVersionHelp(System.out);
                return;
            }

            int exitCode = commandLine.execute(args);
            System.exit(exitCode);
        } catch (PicocliException e) {
            var error = e.getMessage().replaceAll("java\\.lang\\.[^:]+: ", "");
            System.err.println(error);
        }
    }

    @Override
    public void run() {
        out = out.getAbsoluteFile();

        if (!mEngine.isValidForWrite(out)) {
            System.out.println("Invalid path or insufficient rights for: " + out);
            return;
        }
        var photoFiles = generatePhotoFileList();
        var photos = mEngine.generatePhotoList(photoFiles);

        for (var photo : photos) {
            photo.print();
        }

        if (photos.size() < 2) {
            System.out.println("%d photo(s) is not enough to generate a collage".formatted(photos.size()));
            return;
        }

        var settings = new Settings(borderColor, borderSize, width, height);
        mEngine.createCollage(photos, settings);
        mEngine.addPhotos(photos, settings);

        mEngine.write(out);
    }

    private List<File> generatePhotoFileList() {
        var sourceFiles = new ArrayList<File>();
        for (var file : files) {
            if (file.isFile()) {
                sourceFiles.add(file.getAbsoluteFile());
            } else if (file.isDirectory()) {
                try {
                    var subFiles = Files.list(file.toPath()).map(p -> p.toFile().getAbsoluteFile()).filter(f -> f.isFile()).toList();
                    sourceFiles.addAll(subFiles);
                } catch (IOException ex) {
                    LOG.log(Logger.Level.ERROR, ex);
                }
            }
        }

        var imageFiles = sourceFiles.stream()
                .filter(mEngine.getImageFileExtPredicate())
                .sorted()
                .toList();

        return imageFiles;
    }

    static class ColorConverter implements ITypeConverter<Color> {

        @Override
        public Color convert(String value) throws Exception {
            if (!Strings.CS.startsWith(value, "#")) {
                value = "#" + value;
            }

            return Color.decode(value);
        }
    }

    static class LayoutConverter implements ITypeConverter<Layout> {

        @Override
        public Layout convert(String value) throws Exception {
            try {
                return Layout.valueOf(StringUtils.toRootUpperCase(value));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Available layouts: " + Layout.names());
            }

        }
    }

    static class VersionProvider implements IVersionProvider {

        @Override
        public String[] getVersion() throws Exception {
            var c = PixollageCli.class;
            var pomInfo = new PomInfo(c, "se.trixon.pixollage", "cli");

            return new String[]{
                "pixollage-cli  version %s".formatted(pomInfo.getVersion()),
                "Copyright (C) 2026 by Patrik Karlström",
                "Web site https://trixon.se",
                """

                  Licensed under the Apache License, Version 2.0 (the "License");
                  You may obtain a copy of the License at

                       http://www.apache.org/licenses/LICENSE-2.0

                  Unless required by applicable law or agreed to in writing, software
                  distributed under the License is distributed on an "AS IS" BASIS,
                  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
                                """
            };
        }
    }
}
