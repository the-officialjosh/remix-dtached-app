/**
 * dtached/no-hardcoded-colors
 *
 * Enforces the Dtached dark-first design system by blocking:
 * - Light-mode Tailwind colors (bg-white, text-gray-*)
 * - Inline style color values
 * - Arbitrary Tailwind color values
 *
 * Steering reference: #design-tokens-usage
 */

module.exports = {
  meta: {
    type: 'problem',
    docs: {
      description: 'Enforce Dtached design system colors, block light-mode assumptions',
      category: 'Design System',
    },
    schema: [],
    messages: {
      noLightModeTailwind:
        'Avoid light-mode Tailwind color "{{className}}". Use dark-first tokens (bg-zinc-900, text-white, etc.). See DESIGN_TOKENS.md.',
      noInlineColor:
        'Avoid inline style color "{{value}}". Use Tailwind classes instead. See DESIGN_TOKENS.md.',
      noArbitraryColor:
        'Avoid arbitrary Tailwind color "{{className}}". Use design token colors. See DESIGN_TOKENS.md.',
    },
  },

  create(context) {
    // Light-mode colors that shouldn't be used in dark-first design
    const lightModePatterns = [
      /\bbg-white\b/,
      /\bbg-gray-(?:50|100|200)\b/,
      /\btext-gray-(?:800|900)\b/,
      /\btext-black\b(?!.*\bbg-yellow)/,  // text-black OK on yellow buttons
    ];

    // Arbitrary color values
    const arbitraryColorPattern = /\b(?:text|bg|border|ring)-\[#[0-9a-fA-F]{3,8}\]/;
    const arbitraryRgbPattern = /\b(?:text|bg|border|ring)-\[rgb/;

    return {
      JSXAttribute(node) {
        if (node.name.name !== 'className') return;

        const value = node.value;
        if (!value || value.type !== 'Literal' || typeof value.value !== 'string') return;

        const classString = value.value;

        // Check light-mode patterns
        for (const pattern of lightModePatterns) {
          const match = classString.match(pattern);
          if (match) {
            context.report({
              node,
              messageId: 'noLightModeTailwind',
              data: { className: match[0] },
            });
          }
        }

        // Check arbitrary color values
        const arbMatch = classString.match(arbitraryColorPattern) ||
                         classString.match(arbitraryRgbPattern);
        if (arbMatch) {
          context.report({
            node,
            messageId: 'noArbitraryColor',
            data: { className: arbMatch[0] },
          });
        }
      },

      // Check inline style objects for color properties
      Property(node) {
        const parent = node.parent;
        if (!parent || parent.type !== 'ObjectExpression') return;

        // Check if this is inside a style prop
        const grandParent = parent.parent;
        if (!grandParent || grandParent.type !== 'JSXExpressionContainer') return;

        const key = node.key;
        if (!key) return;

        const propName = key.name || key.value;
        const colorProps = ['color', 'backgroundColor', 'borderColor'];

        if (colorProps.includes(propName)) {
          const val = node.value;
          if (val && val.type === 'Literal' && typeof val.value === 'string') {
            context.report({
              node,
              messageId: 'noInlineColor',
              data: { value: val.value },
            });
          }
        }
      },
    };
  },
};
