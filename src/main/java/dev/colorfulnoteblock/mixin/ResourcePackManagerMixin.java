package dev.colorfulnoteblock.mixin;

import com.google.common.collect.ImmutableSet;
import dev.colorfulnoteblock.SamplePackProvider;
import net.minecraft.resource.FileResourcePackProvider;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProvider;
import net.minecraft.resource.ResourceType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(ResourcePackManager.class)
public class ResourcePackManagerMixin {
    @Shadow
    @Final
    @Mutable
    private Set<ResourcePackProvider> providers;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void colorfulnoteblock$addSamplePack(ResourcePackProvider[] providers, CallbackInfo ci) {
        boolean clientResources = false;
        for (ResourcePackProvider provider : providers) {
            if (provider instanceof FileResourcePackProvider fileProvider
                    && ((FileResourcePackProviderAccessor) fileProvider).colorfulnoteblock$getType() == ResourceType.CLIENT_RESOURCES) {
                clientResources = true;
                break;
            }
        }
        if (!clientResources) {
            return;
        }
        this.providers = ImmutableSet.<ResourcePackProvider>builder()
                .addAll(this.providers)
                .add(new SamplePackProvider())
                .build();
    }
}
