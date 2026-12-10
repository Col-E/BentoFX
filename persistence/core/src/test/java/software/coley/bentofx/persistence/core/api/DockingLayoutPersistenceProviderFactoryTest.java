package software.coley.bentofx.persistence.core.api;

import org.junit.jupiter.api.Test;
import software.coley.bentofx.persistence.core.api.provider.DockingLayoutPersistenceProvider;
import software.coley.bentofx.persistence.core.api.provider.LayoutCodecProvider;
import software.coley.bentofx.persistence.core.api.provider.LayoutStorageProvider;
import software.coley.bentofx.persistence.core.impl.provider.DefaultDockingLayoutPersistenceProvider;
import software.coley.bentofx.persistence.testfixtures.provider.ConfigurableLayoutCodecProvider;
import software.coley.bentofx.persistence.testfixtures.provider.InMemoryLayoutStorageProvider;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static software.coley.bentofx.persistence.core.api.DockingLayoutPersistenceProviderFactory.createDockingLayoutPersistenceProvider;
import static software.coley.bentofx.persistence.core.api.LayoutPersistenceProfile.getLayoutPersistenceProfile;

class DockingLayoutPersistenceProviderFactoryTest {

	/**
	 * No storage provider is registered on this module's test class path, so a
	 * provider that still answers a storage question can only have used the
	 * supplied one. The codec count shows the supplied codec was used too.
	 */
	@Test
	void createdProviderSelectsFromTheSuppliedProviders() throws BentoStateException {
		final ConfigurableLayoutCodecProvider codecProvider =
				new ConfigurableLayoutCodecProvider("supplied-codec", true);

		final DockingLayoutPersistenceProvider provider =
				createDockingLayoutPersistenceProvider(
						List.of(codecProvider),
						List.of(new InMemoryLayoutStorageProvider())
				);

		assertThat(provider.isLayoutStored(getLayoutPersistenceProfile("named")))
				.describedAs("whether the empty supplied storage holds a layout")
				.isFalse();
		assertThat(codecProvider.getCreatedCodecCount())
				.describedAs("codecs created by the supplied codec provider")
				.isEqualTo(1);
	}

	@Test
	void createRejectsEmptyCodecProviders() {
		final List<LayoutStorageProvider> storageProviders =
				List.of(new InMemoryLayoutStorageProvider());

		assertThatThrownBy(() -> createDockingLayoutPersistenceProvider(
				List.of(),
				storageProviders
		))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("layoutCodecProviders must not be empty.");
	}

	@Test
	void createRejectsEmptyStorageProviders() {
		final List<LayoutCodecProvider> codecProviders =
				List.of(new ConfigurableLayoutCodecProvider("codec", true));

		assertThatThrownBy(() -> createDockingLayoutPersistenceProvider(
				codecProviders,
				List.of()
		))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("layoutStorageProviders must not be empty.");
	}

	// Passing null to a non-null parameter is what this test checks.
	@SuppressWarnings("NullAway")
	@Test
	void createRejectsNullProviders() {
		final List<LayoutStorageProvider> storageProviders =
				List.of(new InMemoryLayoutStorageProvider());

		assertThatThrownBy(() -> createDockingLayoutPersistenceProvider(
				null,
				storageProviders
		))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("layoutCodecProviders");
	}

	/**
	 * This module registers {@code DefaultDockingLayoutPersistenceProvider} for
	 * {@code ServiceLoader} both ways: a {@code provides} directive in
	 * {@code module-info.java} for the module path, and a
	 * {@code META-INF/services} file for the class path. The test runs on the
	 * class path, so {@code createDockingLayoutPersistenceProvider()} resolves the default rather than
	 * throwing, which is the behavior a class-path application depends on.
	 */
	@Test
	void providerResolvesTheDefaultImplementation() {
		assertThat(createDockingLayoutPersistenceProvider())
				.describedAs("createDockingLayoutPersistenceProvider() resolved from the class path")
				.isInstanceOf(DefaultDockingLayoutPersistenceProvider.class);
	}

	/**
	 * A utility class with only static members has no reason to be
	 * instantiated; the private constructor exists to say so rather than to
	 * silently allow it.
	 */
	@Test
	void utilityClassConstructorThrowsIllegalStateException() throws Exception {
		final Constructor<DockingLayoutPersistenceProviderFactory> constructor =
				DockingLayoutPersistenceProviderFactory.class.getDeclaredConstructor();
		constructor.setAccessible(true);

		assertThatThrownBy(constructor::newInstance)
				.describedAs("reflective instantiation of the utility class")
				.isInstanceOf(InvocationTargetException.class)
				.cause()
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("Utility class");
	}
}
