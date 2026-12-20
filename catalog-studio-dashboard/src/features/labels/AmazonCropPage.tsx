import { AmazonLogo } from "./logos";
import { FlipkartToolLink, MeeshoToolLink, MergeToolLink } from "./LabelToolUi";
import { LabelCropPage } from "./LabelCropPage";

export function AmazonCropPage() {
  return (
    <LabelCropPage
      marketplace="amazon"
      title="Quick Amazon Shipping Label Crop Tool"
      description="Crop Amazon shipping labels with the same width and length rules as Meesho. Choose a label printer or A4 printer, then download a print-ready file."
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
