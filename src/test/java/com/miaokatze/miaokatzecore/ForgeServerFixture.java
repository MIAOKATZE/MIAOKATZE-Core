// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

/** Enters an isolated Forge server classloader for native contracts in their own JavaExec process. */
public final class ForgeServerFixture {

    private ForgeServerFixture() {}

    public static boolean bootstrap(Class<?> entry, String[] args, String... transformers) throws Exception {
        if (!(entry.getClassLoader() instanceof LaunchClassLoader)) {
            List<URL> urls = new ArrayList<>();
            for (String path : System.getProperty("java.class.path")
                .split(File.pathSeparator)) {
                urls.add(
                    new File(path).toURI()
                        .toURL());
            }
            Launch.classLoader = new LaunchClassLoader(urls.toArray(new URL[0]));
            Launch.blackboard = new HashMap<>();
            Launch.blackboard.put("fml.deobfuscatedEnvironment", true);
            Launch.minecraftHome = new File(".");
            Thread.currentThread()
                .setContextClassLoader(Launch.classLoader);
            for (String transformer : transformers) Launch.classLoader.registerTransformer(transformer);
            Launch.classLoader.loadClass("cpw.mods.fml.common.Loader")
                .getMethod("injectData", Object[].class)
                .invoke(
                    null,
                    (Object) new Object[] { "7", "10", "99", "99", "1.7.10", "9.05", new File("."),
                        new ArrayList<>() });
            Launch.classLoader.loadClass(entry.getName())
                .getMethod("main", String[].class)
                .invoke(null, (Object) args);
            return false;
        }
        Thread.currentThread()
            .setName("Server thread");
        Field home = cpw.mods.fml.relauncher.FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, new File("."));
        Field logSide = cpw.mods.fml.relauncher.FMLRelaunchLog.class.getDeclaredField("side");
        logSide.setAccessible(true);
        logSide.set(null, cpw.mods.fml.relauncher.Side.SERVER);
        Object side = Proxy.newProxyInstance(
            entry.getClassLoader(),
            new Class<?>[] { cpw.mods.fml.common.IFMLSidedHandler.class },
            (proxy, method, arguments) -> method.getName()
                .equals("getSide") ? cpw.mods.fml.relauncher.Side.SERVER : null);
        Field delegate = cpw.mods.fml.common.FMLCommonHandler.class.getDeclaredField("sidedDelegate");
        delegate.setAccessible(true);
        delegate.set(cpw.mods.fml.common.FMLCommonHandler.instance(), side);
        net.minecraft.init.Bootstrap.func_151354_b();
        return true;
    }
}
