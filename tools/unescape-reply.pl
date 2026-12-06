# Turns a saved clipboard dump ({"text":"..."} with escaped newlines) into plain markdown.
local $/; my $s = <STDIN>;
$s =~ s/^\{"text":"//;
$s =~ s/"\}?\s*$//;
$s =~ s/\\\\/\x00/g;          # protect real backslashes
$s =~ s/\\n/\n/g;
$s =~ s/\\t/\t/g;
$s =~ s/\\"/"/g;
$s =~ s/\x00/\\/g;
# Some dumps are escaped twice.
$s =~ s/\\n/\n/g;
$s =~ s/\\"/"/g;
print $s;
