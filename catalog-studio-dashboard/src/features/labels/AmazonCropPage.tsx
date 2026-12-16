import { AmazonLogo } from "./logos";
import { FlipkartToolLink, MeeshoToolLink, MergeToolLink } from "./LabelToolUi";
import { LabelCropPage } from "./LabelCropPage";

export function AmazonCropPage() {
  return (
    <LabelCropPage
      marketplace="amazon"
      title="Quick Amazon Shipping Label Crop Tool"
      description="Crop Amazon shipping labels for a thermal label printer or A4 sheet, then optionally add a thank-you card with your review-link QR code."
      logo={<AmazonLogo />}
      extraLinks={
        <>
          <MeeshoToolLink />
          <FlipkartToolLink />
          <MergeToolLink />
        </>
      }
    />
  );
}
