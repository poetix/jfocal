/**
 * Base classes for generated path types, and path types for nullable values and collections.
 *
 * <p>A <em>path</em> is an optic that also offers navigation methods. Generated companion classes
 * nest one path class per optic kind ({@code Lens}, {@code Prism}, {@code Affine},
 * {@code Traversal}); this package holds what they extend and the wrappers they return for
 * {@code @Nullable} components, {@link java.util.List}, {@link java.util.Set} and
 * {@link java.util.Map}.
 */
@NullMarked
package jfocal.path;

import org.jspecify.annotations.NullMarked;
