/**
 * dtached/no-arbitrary-design-values
 *
 * Blocks arbitrary Tailwind values for spacing, font sizes, border radius,
 * and z-index. Atmospheric gradients and gold glow shadows are exempted.
 *
 * Steering reference: #design-tokens-usage
 */

module.exports = {
  meta: {
    type: 'suggestion',
    docs: {
      description: 'Block arbitrary Tailwind design values',
      category: 'Design System',
    },
    schema: [],
    messages: {
      noArbitraryValue:
        'Avoid arbitrary Tailwind value "{{className}}". Use standard Tailwind scale. See DESIGN_TOKENS.md.',
    },
  },

  create(context) {
    // Arbitrary value patterns to block
    const blockedPatterns = [
      /\b(?:p|px|py|pt|pb|pl|pr|m|mx|my|mt|mb|ml|mr|gap)-\[\d+px\]/,  // spacing
      /\btext-\[\d+px\]/,      // font sizes
      /\brounded-\[\d+px\]/,   // border radius
      /\bz-\[\d+\]/,           // z-index
      /\bw-\[\d+px\]/,         // width
      /\bh-\[\d+px\]/,         // height
    ];

    // Allowed arbitrary patterns (brand effects)
    const allowedPatterns = [
      /shadow-\[0_0_\d+px_rgba\(234,179,8/,  // Gold glow
      /bg-\[radial-gradient/,                  // Atmospheric gradients
      /bg-\[linear-gradient/,                  // Linear gradients
    ];

    return {
      JSXAttribute(node) {
        if (node.name.name !== 'className') return;

        const value = node.value;
        if (!value || value.type !== 'Literal' || typeof value.value !== 'string') return;

        const classString = value.value;

        // Check if any allowed patterns match — skip the whole string
        for (const allowed of allowedPatterns) {
          if (allowed.test(classString)) return;
        }

        // Check blocked patterns
        for (const pattern of blockedPatterns) {
          const match = classString.match(pattern);
          if (match) {
            context.report({
              node,
              messageId: 'noArbitraryValue',
              data: { className: match[0] },
            });
          }
        }
      },
    };
  },
};
